package com.flexable.web.ingest.datago;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.flexable.web.ingest.InstrumentInfo;
import com.flexable.web.ingest.InstrumentListing;
import com.flexable.web.ingest.InstrumentSource;
import com.flexable.web.market.Board;

import tools.jackson.databind.JsonNode;

/**
 * 공공데이터포털 금융위원회 시세로 종목 이름·시장·시가총액(mrktTotAmt)을 받는다(공공누리 제1유형, 출처 표시).
 * 코스피·코스닥은 주식시세정보(getStockPriceInfo_V3) 한 번에 오는 전체 목록을 시장 구분(mrktCtg)으로 나누고(KONEX 제외), ETF는 증권상품시세정보(getETFPriceInfo_V3).
 * 기준일 자료가 다음 영업일 13시 이후에 올라오므로 어제부터 하루씩 거슬러 최대 7일까지 찾는다. 시장별로 하루 동안 메모리에 둔다.
 */
public class DatagoInstrumentSource implements InstrumentSource {

	static final String STOCK_SOURCE = "금융위원회 주식시세정보(공공데이터포털)";
	static final String ETF_SOURCE = "금융위원회 증권상품시세정보(공공데이터포털)";

	private record Cached(LocalDate on, InstrumentListing listing) {
	}

	private final DatagoClient client;
	private final Clock clock;
	private final ZoneId zone;
	private final Map<Board, Cached> cache = new EnumMap<>(Board.class);

	public DatagoInstrumentSource(DatagoClient client, Clock clock, ZoneId zone) {
		this.client = client;
		this.clock = clock;
		this.zone = zone;
	}

	@Override
	public String source() {
		return "금융위원회 시세정보(공공데이터포털)";
	}

	@Override
	public synchronized InstrumentListing listing(Board board) {
		LocalDate today = LocalDate.now(clock.withZone(zone));
		Cached c = cache.get(board);
		if (c != null && c.on().equals(today)) {
			return c.listing();
		}
		if (board == Board.ETF) {
			put(board, today, rows(DatagoClient.ETF, today), null, ETF_SOURCE);
		}
		else {
			// 코스피·코스닥은 한 목록에서 나눠 둔다(같은 날 두 번 받지 않게)
			List<JsonNode> rows = rows(DatagoClient.STOCK, today);
			put(Board.KOSPI, today, rows, Board.KOSPI.name(), STOCK_SOURCE);
			put(Board.KOSDAQ, today, rows, Board.KOSDAQ.name(), STOCK_SOURCE);
		}
		Cached got = cache.get(board);
		return got != null && got.on().equals(today) ? got.listing() : new InstrumentListing(List.of(), source(), null);
	}

	/** market이 있으면 mrktCtg가 같은 줄만 남긴다. 비면 캐시에 두지 않는다. */
	private void put(Board board, LocalDate today, List<JsonNode> rows, String market, String sourceName) {
		List<InstrumentInfo> out = new ArrayList<>();
		for (JsonNode row : rows) {
			String code = DatagoClient.text(row, "srtnCd");
			String name = DatagoClient.text(row, "itmsNm");
			if (code.isEmpty() || name.isEmpty() || market != null && !market.equals(DatagoClient.text(row, "mrktCtg"))) {
				continue;
			}
			out.add(new InstrumentInfo(code, name, market, board == Board.ETF ? "ETF" : "STOCK", number(DatagoClient.text(row, "mrktTotAmt"))));
		}
		if (!out.isEmpty()) {
			cache.put(board, new Cached(today, new InstrumentListing(List.copyOf(out), sourceName, null)));
		}
	}

	private List<JsonNode> rows(String path, LocalDate today) {
		for (int back = 1; back <= 7; back++) {
			List<JsonNode> rows = client.items(path, today.minusDays(back));
			if (!rows.isEmpty()) {
				return rows;
			}
		}
		return List.of();
	}

	static Long number(String v) {
		String s = v == null ? "" : v.replace(",", "").trim();
		try {
			return s.isEmpty() || "-".equals(s) ? null : Long.parseLong(s);
		}
		catch (NumberFormatException e) {
			return null;
		}
	}
}
