package com.flexable.web.ingest.datago;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 공공데이터포털 금융위원회 시세 API(https://apis.data.go.kr/1160100) 공통 호출. 기준일(basDt) 하루의 줄을 페이지(numOfRows·pageNo)로 totalCount까지 모두 받는다.
 * 오퍼레이션 이름 끝에 _V3가 붙는다(없으면 returnReasonCode 12).
 * 인증키는 Decoding 값을 쿼리에 한 번만 인코딩해 보낸다. Encoding 값(%가 들어 있음)을 넣으면 먼저 풀어서 같은 값으로 만든다(이중 인코딩이면 30 SERVICE_KEY_IS_NOT_REGISTERED).
 * 인증키가 쿼리 파라미터라 오류 메시지에서 지우고 다시 던진다(로그·ingest_runs에 키가 남지 않게).
 */
public class DatagoClient {

	static final String STOCK = "/GetStockSecuritiesInfoService_V3/getStockPriceInfo_V3";
	static final String ETF = "/GetSecuritiesProductInfoService_V3/getETFPriceInfo_V3";
	static final String BOND_INDEX = "/GetMarketIndexInfoService_V3/getBondMarketIndex_V3";
	static final String GOLD = "/GetGeneralProductInfoService_V3/getGoldPriceInfo_V3";

	static final int PAGE_SIZE = 1000;
	private static final int MAX_PAGES = 20;
	private static final DateTimeFormatter YMD = DateTimeFormatter.BASIC_ISO_DATE;
	private static final JsonMapper JSON = JsonMapper.builder().build();

	private final RestClient http;
	private final String baseUrl;
	private final String serviceKey;

	public DatagoClient(RestClient http, String baseUrl, String serviceKey) {
		this.http = http;
		this.baseUrl = baseUrl;
		this.serviceKey = decodedKey(serviceKey);
	}

	/** Encoding 값이면 풀어서 Decoding 값으로 둔다. Decoding 값(Base64)에는 %가 없다. */
	static String decodedKey(String key) {
		if (key == null || key.isBlank()) {
			return null;
		}
		String k = key.trim();
		return k.contains("%") ? URLDecoder.decode(k, StandardCharsets.UTF_8) : k;
	}

	public boolean hasKey() {
		return serviceKey != null;
	}

	/** basDt 하루의 줄 전체. 자료가 아직 없거나 휴장일이면 빈 목록. 키·호출 오류는 예외. */
	public List<JsonNode> items(String path, LocalDate basDt) {
		if (!hasKey()) {
			throw new IllegalStateException("DATAGO_SERVICE_KEY가 비어 있어요(backend/.env)");
		}
		List<JsonNode> out = new ArrayList<>();
		for (int page = 1; page <= MAX_PAGES; page++) {
			JsonNode body = parse(fetch(path, basDt, page));
			JsonNode items = body.path("items").path("item");
			int before = out.size();
			if (items.isArray()) {
				items.forEach(out::add);
			}
			else if (items.isObject()) {
				out.add(items);
			}
			if (out.size() == before || out.size() >= body.path("totalCount").asInt(0)) {
				break;
			}
		}
		return out;
	}

	private String fetch(String path, LocalDate basDt, int page) {
		URI uri = URI.create(baseUrl + path + "?serviceKey=" + URLEncoder.encode(serviceKey, StandardCharsets.UTF_8)
				+ "&resultType=json&numOfRows=" + PAGE_SIZE + "&pageNo=" + page + "&basDt=" + basDt.format(YMD));
		try {
			return http.get().uri(uri).retrieve().body(String.class);
		}
		catch (RestClientException e) {
			throw new IllegalStateException("공공데이터포털 호출 실패(" + path + "): " + mask(e.getMessage()));
		}
	}

	/** response.body를 돌려준다. 게이트웨이 오류(OpenAPI_ServiceResponse)·resultCode 오류는 예외, 자료 없음(03)은 빈 body. */
	static JsonNode parse(String text) {
		if (text == null || text.isBlank()) {
			return JSON.createObjectNode();
		}
		JsonNode root;
		try {
			root = JSON.readTree(text);
		}
		catch (JacksonException e) {
			throw new IllegalStateException("공공데이터포털 응답이 JSON이 아니에요: " + text.substring(0, Math.min(200, text.length())).strip());
		}
		JsonNode gateway = root.path("OpenAPI_ServiceResponse").path("cmmMsgHeader");
		if (!gateway.isMissingNode()) {
			throw new IllegalStateException("공공데이터포털 오류 " + gateway.path("returnReasonCode").asString("") + " "
					+ gateway.path("errMsg").asString("") + "(" + gateway.path("returnAuthMsg").asString("") + ")");
		}
		JsonNode response = root.path("response");
		String code = response.path("header").path("resultCode").asString("");
		if ("03".equals(code)) {
			return JSON.createObjectNode();
		}
		if (!code.isEmpty() && !"00".equals(code)) {
			throw new IllegalStateException("공공데이터포털 오류 " + code + " " + response.path("header").path("resultMsg").asString(""));
		}
		return response.path("body");
	}

	private String mask(String message) {
		String m = String.valueOf(message);
		return m.replace(serviceKey, "***").replace(URLEncoder.encode(serviceKey, StandardCharsets.UTF_8), "***");
	}

	/** 줄의 문자열 칸(앞뒤 공백 제거). 없으면 빈 문자열. */
	static String text(JsonNode row, String field) {
		JsonNode v = row.path(field);
		return v.isValueNode() ? v.asString("").trim() : "";
	}
}
