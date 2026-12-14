import { readFile, writeFile } from 'node:fs/promises';

const output = new URL('../dist/', import.meta.url);
const title = '텅장관리 소개 · SOLPA';
const description = '오늘 쓸 수 있는 돈을 알려 주는 생활비 관리 앱. 거래 기록, 예정 지출, 시드머니와 솔파 연동을 살펴보세요.';
const page = 'https://solpa.shinhanacademy.co.kr/info-app';
const image = 'https://solpa.shinhanacademy.co.kr/info/app/share.jpg';
const html = await readFile(new URL('index.html', output), 'utf8');
const tags = [
  `<meta name="description" content="${description}" />`,
  `<link rel="canonical" href="${page}" />`,
  '<meta property="og:type" content="website" />',
  '<meta property="og:locale" content="ko_KR" />',
  '<meta property="og:site_name" content="SOLPA" />',
  `<meta property="og:url" content="${page}" />`,
  `<meta property="og:title" content="${title}" />`,
  `<meta property="og:description" content="${description}" />`,
  `<meta property="og:image" content="${image}" />`,
  '<meta property="og:image:type" content="image/jpeg" />',
  '<meta property="og:image:width" content="1200" />',
  '<meta property="og:image:height" content="630" />',
  '<meta property="og:image:alt" content="텅장관리 홈과 소비 분석 화면" />',
  '<meta name="twitter:card" content="summary_large_image" />',
].join('\n    ');

await writeFile(
  new URL('info-app.html', output),
  html.replace(/<title>.*?<\/title>/, `<title>${title}</title>`)
    .replace(/<meta name="description"[^>]*>/, tags),
);
