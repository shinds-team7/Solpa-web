package com.flexable.web.ingest.datago;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import com.flexable.web.ingest.IndexSource;
import com.flexable.web.market.IndexKey;
import com.flexable.web.market.InsightDtos.IndexValue;

import tools.jackson.databind.JsonNode;

/**
 * 시장 띠의 채권지수·금 칸(decisions/2026-10-26-invest-insight-redesign ⑤). 공공데이터포털 금융위원회 시세는 basDt 하루를 부르면 그날 전체 목록이 오므로 날짜마다 한 번 부른다.
 * - KRXBOND: 지수시세정보 getBondMarketIndex_V3. 지수명(idxNm)이 설정값과 같은 줄의 총수익지수 종가(totBnfIdxClpr)
 * - GOLD: 일반상품시세정보 getGoldPriceInfo_V3. 단축코드(srtnCd)가 설정값과 같은 줄의 종가(clpr, 원/g)
 * 기준일 자료가 다음 영업일 13시 이후에 올라와 평일 18:30 수집에서는 그날 값이 아직 없다(빈 목록 → 빈 날로 넘김). 띠에는 전 영업일 값이 보이고,
 * 늦게 올라온 날은 IndexSyncJob의 recheckDays 다시 받기로 채운다.
 * 목록은 있는데 고를 줄이 없으면 설정값이 틀린 것이라 실제 이름·코드를 메시지에 담아 실패시킨다(ingest_runs에서 확인).
 */
public class DatagoMarketIndexSource implements IndexSource {

	/** 칸마다 경로, 고를 칸, 값 칸. */
	private record Spec(String path, String matchField, String valueField) {
	}

	private static final Map<IndexKey, Spec> SPECS = Map.of(
			IndexKey.KRXBOND, new Spec(DatagoClient.BOND_INDEX, "idxNm", "totBnfIdxClpr"),
			IndexKey.GOLD, new Spec(DatagoClient.GOLD, "srtnCd", "clpr"));

	private final DatagoClient client;
	private final Map<IndexKey, String> match;
	private final Duration callDelay;

	public DatagoMarketIndexSource(DatagoClient client, String bondIndexName, String goldSrtnCd, Duration callDelay) {
		this.client = client;
		this.match = Map.of(IndexKey.KRXBOND, bondIndexName, IndexKey.GOLD, goldSrtnCd);
		this.callDelay = callDelay;
	}

	@Override
	public String source() {
		return "금융위원회";
	}

	/** 키가 없으면 받을 칸이 없다(그 칸은 띠에서 빠진다). */
	@Override
	public Set<IndexKey> keys() {
		return client.hasKey() ? SPECS.keySet() : Set.of();
	}

	@Override
	public List<IndexValue> daily(IndexKey key, LocalDate from, LocalDate to) {
		Spec spec = SPECS.get(key);
		if (spec == null) {
			throw new IllegalArgumentException("금융위원회 시세로 받을 수 없는 칸: " + key);
		}
		List<IndexValue> out = new ArrayList<>();
		for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
			if (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
				continue;
			}
			pause();
			BigDecimal v = pick(client.items(spec.path(), d), spec, match.get(key));
			if (v != null) {
				out.add(new IndexValue(d, v));
			}
		}
		return out;
	}

	/** 그날 목록에서 고를 줄의 값. 목록이 비면(휴장일·아직 안 올라옴) null, 값이 결측이면 null. 목록은 있는데 고를 줄이 없으면 예외. */
	private static BigDecimal pick(List<JsonNode> rows, Spec spec, String wanted) {
		if (rows.isEmpty()) {
			return null;
		}
		Set<String> seen = new TreeSet<>();
		for (JsonNode row : rows) {
			String name = DatagoClient.text(row, spec.matchField());
			if (name.equals(wanted)) {
				return decimal(DatagoClient.text(row, spec.valueField()));
			}
			if (!name.isEmpty()) {
				seen.add(name);
			}
		}
		throw new IllegalStateException(spec.matchField() + "=" + wanted + " 줄이 없어요. 있는 값: " + String.join(", ", seen));
	}

	/** "1,234.56" → 1234.56. 빈 값·"-"·0 이하·숫자 아님은 결측(null). */
	static BigDecimal decimal(String v) {
		String s = v == null ? "" : v.replace(",", "").trim();
		if (s.isEmpty() || "-".equals(s)) {
			return null;
		}
		try {
			BigDecimal b = new BigDecimal(s);
			return b.signum() > 0 ? b : null;
		}
		catch (NumberFormatException e) {
			return null;
		}
	}

	private void pause() {
		if (callDelay.isZero() || callDelay.isNegative()) {
			return;
		}
		try {
			Thread.sleep(callDelay);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("중단됨", e);
		}
	}
}
