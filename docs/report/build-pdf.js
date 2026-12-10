// Renders docs/report/report.html to report.pdf at the repository root.
// Hand-drawn figures are embedded when docs/figures/fsm-hand-drawn.jpg and cfg-hand-drawn.jpg exist.
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright');

const dir = __dirname;
const root = path.resolve(dir, '..', '..');
let html = fs.readFileSync(path.join(dir, 'report.html'), 'utf8');
html = html.replace(/<div class="hand" data-src="([^"]+)" data-caption="([^"]+)"><\/div>/g, (_, src, caption) => {
  const file = path.resolve(dir, src);
  const body = fs.existsSync(file)
    ? `<img src="${src}" alt="${caption}">`
    : `<div class="placeholder">Insert the photo of the hand-drawn diagram as ${path.relative(root, file)} and rebuild.</div>`;
  return `<figure>${body}<figcaption>${caption}</figcaption></figure>`;
});
const tmp = path.join(dir, '.report.render.html');
fs.writeFileSync(tmp, html);
(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage();
  await page.goto('file://' + tmp, { waitUntil: 'load' });
  await page.pdf({ path: path.join(root, 'report.pdf'), format: 'A4', printBackground: true, preferCSSPageSize: true,
    displayHeaderFooter: true, headerTemplate: '<span></span>',
    footerTemplate: '<div style="font-size:8px;width:100%;text-align:center;color:#666">CA4 · <span class="pageNumber"></span> / <span class="totalPages"></span></div>' });
  await browser.close();
  fs.unlinkSync(tmp);
  console.log('wrote ' + path.join(root, 'report.pdf'));
})();
