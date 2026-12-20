package com.flexable.web.ingest.datago;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.flexable.web.ingest.FallbackInstrumentSource;
import com.flexable.web.ingest.InstrumentInfo;
import com.flexable.web.ingest.InstrumentListing;
import com.flexable.web.ingest.InstrumentSource;
import com.flexable.web.market.Board;

/** 공공데이터포털 금융위원회 주식시세정보·증권상품시세정보 응답 fixture(필드 이름은 공공데이터포털 명세 기준). 외부 호출 없음. */
class DatagoInstrumentSourceTest {

	private static final String BASE = "https://datago.test/1160100";
	// 2026-10-20(화) 09:00 KST → 어제(10-19)부터 찾는다
	private final Clock clock = Clock.fixed(Instant.parse("2026-10-20T00:00:00Z"), ZoneOffset.UTC);

	static String url(String path, String key, int page, String basDt) {
		return BASE + path + "?serviceKey=" + key + "&resultType=json&numOfRows=" + DatagoClient.PAGE_SIZE + "&pageNo=" + page + "&basDt=" + basDt;
	}

	static String body(int totalCount, String items) {
		return "{\"response\":{\"header\":{\"resultCode\":\"00\",\"resultMsg\":\"NORMAL SERVICE.\"},\"body\":{\"numOfRows\":" + DatagoClient.PAGE_SIZE
				+ ",\"pageNo\":1,\"totalCount\":" + totalCount + ",\"items\":" + items + "}}}";
	}

	private DatagoInstrumentSource source(RestClient http, String key) {
		return new DatagoInstrumentSource(new DatagoClient(http, BASE, key), clock, ZoneId.of("Asia/Seoul"));
	}

	@Test
	void 빈_날은_앞_날짜로_다시_찾고_페이지를_넘겨_코스피_코스닥을_나누고_코넥스는_뺀다() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		DatagoInstrumentSource p = source(builder.build(), "KEY");
		// 아직 안 올라온 날은 items가 빈 문자열로 온다
		server.expect(requestTo(url(DatagoClient.STOCK, "KEY", 1, "20261019"))).andRespond(withSuccess(body(0, "\"\""), MediaType.APPLICATION_JSON));
		server.expect(requestTo(url(DatagoClient.STOCK, "KEY", 1, "20261018"))).andRespond(withSuccess(body(4, """
				{"item":[
				 {"basDt":"20261018","srtnCd":"005930","itmsNm":"삼성전자","mrktCtg":"KOSPI","mrktTotAmt":"1274488736544000"},
				 {"basDt":"20261018","srtnCd":"247540","itmsNm":"에코프로비엠","mrktCtg":"KOSDAQ","mrktTotAmt":"17000000000000"}]}
				"""), MediaType.APPLICATION_JSON));
		server.expect(requestTo(url(DatagoClient.STOCK, "KEY", 2, "20261018"))).andRespond(withSuccess(body(4, """
				{"item":[
				 {"basDt":"20261018","srtnCd":"000660","itmsNm":"SK하이닉스","mrktCtg":"KOSPI","mrktTotAmt":"-"},
				 {"basDt":"20261018","srtnCd":"217320","itmsNm":"코넥스종목","mrktCtg":"KONEX","mrktTotAmt":"1000"}]}
				"""), MediaType.APPLICATION_JSON));

		InstrumentListing kospi = p.listing(Board.KOSPI);
		InstrumentListing kosdaq = p.listing(Board.KOSDAQ); // 같은 날 받은 목록에서 나눈다(요청 없음)
		server.verify();
		assertThat(kospi.items()).containsExactly(
				new InstrumentInfo("005930", "삼성전자", "KOSPI", "STOCK", 1274488736544000L),
				new InstrumentInfo("000660", "SK하이닉스", "KOSPI", "STOCK", null));
		assertThat(kospi.source()).isEqualTo(DatagoInstrumentSource.STOCK_SOURCE);
		assertThat(kosdaq.items()).containsExactly(new InstrumentInfo("247540", "에코프로비엠", "KOSDAQ", "STOCK", 17000000000000L));
		// 같은 날 두 번째는 캐시(요청 없음)
		assertThat(p.listing(Board.KOSPI).items()).hasSize(2);
	}

	@Test
	void ETF는_증권상품시세에서_시장_구분_없이_받는다() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		DatagoInstrumentSource p = source(builder.build(), "KEY");
		server.expect(requestTo(url(DatagoClient.ETF, "KEY", 1, "20261019"))).andRespond(withSuccess(body(1, """
				{"item":[{"basDt":"20261019","srtnCd":"069500","itmsNm":"KODEX 200","mrktTotAmt":"9000000000000"}]}
				"""), MediaType.APPLICATION_JSON));

		InstrumentListing etf = p.listing(Board.ETF);
		server.verify();
		assertThat(etf.items()).containsExactly(new InstrumentInfo("069500", "KODEX 200", null, "ETF", 9000000000000L));
		assertThat(etf.source()).isEqualTo(DatagoInstrumentSource.ETF_SOURCE);
	}

	@Test
	void 인증키는_Decoding_값도_Encoding_값도_한_번만_인코딩해_보낸다() {
		for (String key : List.of("ab+c/d==", "ab%2Bc%2Fd%3D%3D")) {
			RestClient.Builder builder = RestClient.builder();
			MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
			server.expect(requestTo(url(DatagoClient.ETF, "ab%2Bc%2Fd%3D%3D", 1, "20261019"))).andRespond(withSuccess(body(1,
					"{\"item\":[{\"srtnCd\":\"069500\",\"itmsNm\":\"KODEX 200\",\"mrktTotAmt\":\"1\"}]}"), MediaType.APPLICATION_JSON));
			assertThat(source(builder.build(), key).listing(Board.ETF).items()).hasSize(1);
			server.verify();
		}
	}

	@Test
	void 키가_없거나_호출이_실패하면_예외이고_메시지에_키가_남지_않는다() {
		assertThatThrownBy(() -> source(RestClient.create(), " ").listing(Board.KOSPI)).hasMessageContaining("DATAGO_SERVICE_KEY");

		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		server.expect(requestTo(url(DatagoClient.ETF, "SECRET", 1, "20261019"))).andRespond(withStatus(HttpStatus.UNAUTHORIZED)
			.body("Unauthorized SECRET").contentType(MediaType.TEXT_PLAIN));
		assertThatThrownBy(() -> source(builder.build(), "SECRET").listing(Board.ETF))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("401")
			.message().doesNotContain("SECRET");

		// 게이트웨이 오류는 200이어도 이유 코드를 담아 실패
		RestClient.Builder b2 = RestClient.builder();
		MockRestServiceServer s2 = MockRestServiceServer.bindTo(b2).build();
		s2.expect(requestTo(url(DatagoClient.STOCK, "K", 1, "20261019"))).andRespond(withSuccess("""
				{"OpenAPI_ServiceResponse":{"cmmMsgHeader":{"errMsg":"SERVICE_KEY_IS_NOT_REGISTERED_ERROR","returnAuthMsg":"등록되지 않은 서비스키","returnReasonCode":"30"}}}
				""", MediaType.APPLICATION_JSON));
		assertThatThrownBy(() -> source(b2.build(), "K").listing(Board.KOSPI)).hasMessageContaining("30 SERVICE_KEY_IS_NOT_REGISTERED_ERROR");
	}

	@Test
	void 키가_없으면_시장별로_키움_대체_소스로_받는다() {
		InstrumentSource kiwoom = new InstrumentSource() {
			@Override
			public String source() {
				return "키움";
			}

			@Override
			public InstrumentListing listing(Board board) {
				return new InstrumentListing(List.of(new InstrumentInfo("005930", "삼성전자", "KOSPI", "STOCK", 1L)), "키움", null);
			}
		};
		InstrumentListing l = new FallbackInstrumentSource(source(RestClient.create(), null), kiwoom).listing(Board.KOSPI);
		assertThat(l.source()).isEqualTo("키움");
		assertThat(l.note()).contains("금융위원회");
	}
}
