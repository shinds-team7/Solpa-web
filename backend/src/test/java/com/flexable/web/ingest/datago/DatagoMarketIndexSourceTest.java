package com.flexable.web.ingest.datago;

import static com.flexable.web.ingest.datago.DatagoInstrumentSourceTest.body;
import static com.flexable.web.ingest.datago.DatagoInstrumentSourceTest.url;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.flexable.web.market.IndexKey;
import com.flexable.web.market.InsightDtos.IndexValue;

/** 공공데이터포털 금융위원회 지수시세정보(채권지수)·일반상품시세정보(금) 응답 fixture. 외부 호출 없음. */
class DatagoMarketIndexSourceTest {

	private static final String BASE = "https://datago.test/1160100";

	private static DatagoMarketIndexSource source(RestClient http, String key, String bondIndexName) {
		return new DatagoMarketIndexSource(new DatagoClient(http, BASE, key), bondIndexName, "04020000", Duration.ZERO);
	}

	@Test
	void 채권지수는_설정한_지수명의_총수익지수를_고르고_아직_없는_날과_결측은_뺀다() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		DatagoMarketIndexSource s = source(builder.build(), "K", "KRX 채권지수");

		server.expect(requestTo(url(DatagoClient.BOND_INDEX, "K", 1, "20261027"))).andRespond(withSuccess(body(2, """
				{"item":[
				 {"basDt":"20261027","idxNm":"KTB 지수","totBnfIdxClpr":"12345.67","nPrcIdxClpr":"10001.00"},
				 {"basDt":"20261027","idxNm":"KRX 채권지수","totBnfIdxClpr":"191.35","nPrcIdxClpr":"110.02"}]}
				"""), MediaType.APPLICATION_JSON));
		server.expect(requestTo(url(DatagoClient.BOND_INDEX, "K", 1, "20261028")))
			.andRespond(withSuccess(body(1, "{\"item\":[{\"idxNm\":\"KRX 채권지수\",\"totBnfIdxClpr\":\"-\"}]}"), MediaType.APPLICATION_JSON));
		// 수집 날(10-29) 자료는 다음 영업일 13시 이후에 올라온다 → 빈 날(실패 아님)
		server.expect(requestTo(url(DatagoClient.BOND_INDEX, "K", 1, "20261029"))).andRespond(withSuccess(body(0, "\"\""), MediaType.APPLICATION_JSON));

		assertThat(s.daily(IndexKey.KRXBOND, LocalDate.of(2026, 10, 27), LocalDate.of(2026, 10, 29)))
			.containsExactly(new IndexValue(LocalDate.of(2026, 10, 27), new BigDecimal("191.35")));
		server.verify();
	}

	@Test
	void 금은_설정한_단축코드의_종가를_원_단위로_고르고_주말은_부르지_않는다() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		DatagoMarketIndexSource s = source(builder.build(), "K", "KRX 채권지수");

		server.expect(requestTo(url(DatagoClient.GOLD, "K", 1, "20261023"))).andRespond(withSuccess(body(2, """
				{"item":[
				 {"basDt":"20261023","srtnCd":"04020100","itmsNm":"미니금 100g","clpr":"151900"},
				 {"basDt":"20261023","srtnCd":"04020000","itmsNm":"금 99.99_1kg","clpr":"151200","vs":"-400"}]}
				"""), MediaType.APPLICATION_JSON));
		server.expect(requestTo(url(DatagoClient.GOLD, "K", 1, "20261026")))
			.andRespond(withSuccess(body(1, "{\"item\":{\"srtnCd\":\"04020000\",\"clpr\":150800}}"), MediaType.APPLICATION_JSON));

		// 10-24(토)·10-25(일)은 부르지 않는다. 한 줄이면 item이 배열이 아니라 객체로 올 수 있다
		assertThat(s.daily(IndexKey.GOLD, LocalDate.of(2026, 10, 23), LocalDate.of(2026, 10, 26))).containsExactly(
				new IndexValue(LocalDate.of(2026, 10, 23), new BigDecimal("151200")), new IndexValue(LocalDate.of(2026, 10, 26), new BigDecimal("150800")));
		server.verify();
	}

	@Test
	void 설정값이_틀리면_실제_이름을_담아_실패하고_키가_없으면_칸이_없다() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		DatagoMarketIndexSource s = source(builder.build(), "K", "없는 지수");
		server.expect(requestTo(url(DatagoClient.BOND_INDEX, "K", 1, "20261027"))).andRespond(withSuccess(body(2,
				"{\"item\":[{\"idxNm\":\"KRX 채권지수\",\"totBnfIdxClpr\":\"191.35\"},{\"idxNm\":\"KTB 지수\"}]}"), MediaType.APPLICATION_JSON));

		assertThatThrownBy(() -> s.daily(IndexKey.KRXBOND, LocalDate.of(2026, 10, 27), LocalDate.of(2026, 10, 27)))
			.hasMessageContaining("없는 지수")
			.hasMessageContaining("KRX 채권지수, KTB 지수");
		assertThat(source(RestClient.create(), "", "KRX 채권지수").keys()).isEmpty();
		assertThat(s.keys()).containsExactlyInAnyOrder(IndexKey.KRXBOND, IndexKey.GOLD);
		assertThat(s.source()).isEqualTo("금융위원회");
		assertThatThrownBy(() -> s.daily(IndexKey.USDKRW, LocalDate.of(2026, 10, 27), LocalDate.of(2026, 10, 27)))
			.isInstanceOf(IllegalArgumentException.class);
	}
}
