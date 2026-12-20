package com.flexable.web.ingest;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 시장 띠 중 키움 밖 칸의 수집 설정(decisions/2026-10-26-invest-insight-redesign ⑤). 채권지수·금 칸은 공공데이터포털 키(`app.ingest.datago`)를 쓴다.
 *
 * @param koreaeximBaseUrl 한국수출입은행 현재환율 API 주소
 * @param koreaeximAuthKey 한국수출입은행 인증키(KOREAEXIM_AUTH_KEY). 비어 있으면 환율 칸을 건너뛴다
 * @param bondIndexName 금융위원회 지수시세정보(채권지수)에서 고를 지수명(idxNm)
 * @param goldSrtnCd 금융위원회 일반상품시세정보(금)에서 고를 단축코드(srtnCd)
 * @param callDelay 날짜별 호출 사이 쉬는 시간
 */
@ConfigurationProperties("app.ingest.indices")
public record MarketIndexProperties(String koreaeximBaseUrl, String koreaeximAuthKey, String bondIndexName, String goldSrtnCd,
		Duration callDelay) {

	public MarketIndexProperties {
		koreaeximBaseUrl = koreaeximBaseUrl == null || koreaeximBaseUrl.isBlank()
				? "https://oapi.koreaexim.go.kr/site/program/financial/exchangeJSON" : koreaeximBaseUrl;
		bondIndexName = bondIndexName == null || bondIndexName.isBlank() ? "KRX 채권지수" : bondIndexName.trim();
		goldSrtnCd = goldSrtnCd == null || goldSrtnCd.isBlank() ? "04020000" : goldSrtnCd.trim();
		callDelay = callDelay == null ? Duration.ofMillis(100) : callDelay;
	}
}
