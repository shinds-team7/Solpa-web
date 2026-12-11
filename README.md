# Solpa (솔파)

**모아 둔 돈으로 다음 금융 선택을 연습하는 웹 서비스입니다.**

예금과 적금을 같은 조건으로 비교하고, 지난 주가와 공시를 보며 매매를 연습할 수 있습니다. 시작 금액과 매달 모을 수 있는 돈을 입력하면 목표까지의 여러 경로도 비교해 볼 수 있습니다.

**[솔파 체험하기](https://solpa.shinhanacademy.co.kr/home)** · [프로젝트 소개](https://solpa.shinhanacademy.co.kr/info-web) · [텅장관리 앱](https://github.com/shinds-team7/Teongjang-app)

로그인 없이 둘러볼 수 있습니다. 시나리오 저장, 앱 연동, 월간 대회 참여에는 웹 계정이 필요합니다.

## 주요 화면

| 투자 인사이트 | 과거 시장 연습 |
| :---: | :---: |
| ![주가 차트에서 공시 사건을 살펴보는 투자 인사이트](public/landing/screens/invest.webp) | ![과거 시세와 공시를 보고 매매 판단을 연습하는 화면](public/landing/screens/sim.webp) |
| **예적금 비교** | **AI 목표설계** |
| ![예적금 상품을 비교하는 화면](public/landing/screens/savings.webp) | ![시작 금액과 기간에 따른 목표 시나리오를 비교하는 화면](public/landing/screens/goal.webp) |

## 무엇을 할 수 있나요?

| 해 보고 싶은 일 | 솔파에서 할 수 있는 것 |
| --- | --- |
| 같은 돈을 어디에 넣을지 비교하기 | [적금](https://solpa.shinhanacademy.co.kr/savings)과 [정기예금](https://solpa.shinhanacademy.co.kr/deposit)은 같은 금액과 기간으로 만기 수령액을 비교합니다. [파킹통장](https://solpa.shinhanacademy.co.kr/parking)과 [CMA](https://solpa.shinhanacademy.co.kr/cma)는 공시된 금리와 적용 조건을 살펴봅니다. |
| 주가가 움직인 날 살펴보기 | [투자 인사이트](https://solpa.shinhanacademy.co.kr/invest)의 차트에서 사건 핀을 눌러 관련 공시를 읽습니다. 가격 움직임을 함께 보여 주며 원인을 단정하지 않습니다. |
| 실전 전에 매수·유지·매도 연습하기 | [과거 시장 연습](https://solpa.shinhanacademy.co.kr/simulation?mode=past)은 실제 과거 시세와 공시를 재생합니다. [가상 시뮬레이션](https://solpa.shinhanacademy.co.kr/simulation?mode=virtual)은 가상 기업과 시세를 사용합니다. [월간 대회](https://solpa.shinhanacademy.co.kr/simulation?mode=contest)는 회원이 참가하는 별도 모드입니다. |
| 목표에 얼마나 가까워질지 알아보기 | [AI 목표설계](https://solpa.shinhanacademy.co.kr/goal)에서 시작 금액, 월 납입액, 기한을 입력하고 안정·균형·적극 시나리오를 비교합니다. 결과는 과거 데이터를 바탕으로 계산한 추정치이며 수익을 보장하지 않습니다. |
| 금융 기초와 청년 정책 알아보기 | [금융 가이드](https://solpa.shinhanacademy.co.kr/guide), [투자 성향 테스트](https://solpa.shinhanacademy.co.kr/type/test), [청년 금융 소식](https://solpa.shinhanacademy.co.kr/news)에서 개념과 관련 공고를 찾아볼 수 있습니다. 가입·신청 조건은 각 기관의 공식 안내를 확인하세요. |

솔파는 금융 교육용 서비스입니다. 실제 주문이나 금융상품 가입을 중개하지 않습니다.

## 텅장관리 앱과의 관계

텅장관리에서 확정한 시드머니를 솔파의 시작 금액으로 가져올 수 있습니다. 앱에서 발급한 연동 코드를 사용자가 입력해야 연결되며, 원본 거래 내역과 지출 카테고리는 웹으로 보내지 않습니다. 두 서비스는 별도 계정을 쓰고, 앱 없이도 솔파를 이용할 수 있습니다.

## 코드 구조

웹은 React, TypeScript, Vite로 만들었습니다. Java 21과 Spring Boot 기반의 API는 MySQL에 데이터를 저장하고 Flyway로 스키마를 관리합니다. 사용자 요청을 받는 API와 외부 데이터를 모으는 워커는 같은 백엔드에서 다른 프로필로 실행됩니다. 이자와 시뮬레이션 결과는 서버가 계산하고, AI는 목표 조합 제안과 해설, 가상 공시 등에 쓰입니다.

| 경로 | 내용 |
| --- | --- |
| [`src/`](src/) | 웹 화면, 라우팅, 차트, API 클라이언트 |
| [`backend/`](backend/) | 솔파 API, 금융 계산, 데이터 수집 워커 |
| [`mobile-demo/`](mobile-demo/) | `/m`에 배포되는 전시용 앱 시연. 앱 본체와 별개입니다. |
| [`docs/contracts/`](docs/contracts/) | 웹 API 계약 |
| [`tests/policy/`](tests/policy/) | 금융 계산과 상태 규칙의 테스트 사례 |

## 로컬에서 실행하기

**Node.js 22, npm, JDK 21**이 필요합니다. 다음은 Bash 기준입니다. Windows PowerShell에서는 `./gradlew` 대신 `./gradlew.bat`를 사용하세요.

터미널 1: 웹 화면을 실행합니다.

```bash
git clone https://github.com/shinds-team7/Solpa-web.git
cd Solpa-web
npm ci
npm run dev
```

터미널 2: API를 사용하는 화면까지 보려면 저장소의 `backend/`에서 서버를 실행합니다.

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

[localhost:5173](http://localhost:5173)에서 웹을 엽니다. `/api` 요청은 로컬 서버 `8080`으로 전달되고, 서버는 H2를 사용합니다. 이 구성만으로 운영 금융 데이터, 소셜 로그인, 실제 앱 연동까지 재현되지는 않습니다.

### 빌드와 검사

저장소 루트에서 실행합니다. 전체 빌드와 타입 검사는 전시용 앱 시연을 포함합니다.

```bash
npm --prefix mobile-demo ci
npm run check:api
npm run typecheck
npm run build
(cd backend && ./gradlew test)
```

웹만 빌드할 때는 `npm run build:web`을 사용합니다. [OpenAPI 명세](docs/contracts/web-api.yaml)와 [금융 계산 정책](docs/policies.md)도 함께 볼 수 있습니다.

## 피드백

문제나 개선 제안은 [GitHub Issues](https://github.com/shinds-team7/Solpa-web/issues)에 남겨 주세요. 화면 주소와 재현 순서를 적되, 이메일·시드머니·연동 코드 같은 개인 정보는 제외해 주세요.

신한 DS 금융SW 아카데미 7기 7팀의 프로젝트입니다.
