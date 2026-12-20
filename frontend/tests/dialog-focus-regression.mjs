import { spawn } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const FRONTEND_DIR = path.resolve(__dirname, '..');

const MODE = process.argv.includes('--dev') ? 'dev' : 'preview';
const PORT = MODE === 'dev' ? 5179 : 4179;
const BASE_URL = `http://127.0.0.1:${PORT}`;
const CDP_PORT = MODE === 'dev' ? 9236 : 9235;

const NPM_CMD = process.platform === 'win32' ? 'npm.cmd' : 'npm';

const CHROME_CANDIDATES = [
  process.env.CHROME_PATH,
  'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
  'C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe',
  '/usr/bin/google-chrome',
  '/usr/bin/chromium',
  '/usr/bin/chromium-browser',
].filter(Boolean);

const CHROME_PATH = CHROME_CANDIDATES.find((p) => fs.existsSync(p));
if (!CHROME_PATH) {
  throw new Error('Chrome/Chromium executable not found. Set CHROME_PATH to run regression tests.');
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

class Cdp {
  constructor(wsUrl) {
    this.ws = new WebSocket(wsUrl);
    this.id = 0;
    this.pending = new Map();
    this.listeners = new Map();
  }
  async connect() {
    await new Promise((res, rej) => {
      this.ws.addEventListener('open', res, { once: true });
      this.ws.addEventListener('error', rej, { once: true });
    });
    this.ws.addEventListener('message', (ev) => {
      const msg = JSON.parse(ev.data.toString());
      if (msg.id && this.pending.has(msg.id)) {
        const { res, rej } = this.pending.get(msg.id);
        this.pending.delete(msg.id);
        msg.error ? rej(new Error(msg.error.message)) : res(msg.result);
      } else if (msg.method) {
        for (const fn of this.listeners.get(msg.method) || []) fn(msg.params);
      }
    });
  }
  send(method, params = {}) {
    const id = ++this.id;
    this.ws.send(JSON.stringify({ id, method, params }));
    return new Promise((res, rej) => this.pending.set(id, { res, rej }));
  }
  on(method, fn) {
    if (!this.listeners.has(method)) this.listeners.set(method, []);
    this.listeners.get(method).push(fn);
  }
  close() {
    this.ws.close();
  }
}

async function js(cdp, expr) {
  const r = await cdp.send('Runtime.evaluate', {
    expression: `(async () => { ${expr} })()`,
    awaitPromise: true,
    returnByValue: true,
  });
  if (r.exceptionDetails) {
    throw new Error(`JS error: ${r.exceptionDetails.text}`);
  }
  return r.result?.value;
}

async function waitFor(cdp, expr, label, timeout = 15000) {
  const end = Date.now() + timeout;
  while (Date.now() < end) {
    if (await js(cdp, `return Boolean(${expr});`)) return;
    await sleep(60);
  }
  const dbg = await js(cdp, "return window.location.href + ' :: ' + (document.querySelector('main')?.innerText || '').slice(0, 180);").catch(() => '');
  throw new Error(`Timeout waiting for: ${label} (${dbg})`);
}

function assert(cond, message) {
  if (!cond) throw new Error(`Assertion failed: ${message}`);
}

async function typeAndVerifyFocus(cdp, selector, text, expectedId, expectedFinalValue = text) {
  await js(cdp, `
    const el = document.querySelector(${JSON.stringify(selector)});
    if (!el) throw new Error('Missing element: ' + ${JSON.stringify(selector)});
    el.click();
    el.focus();
  `);
  await sleep(25);
  assert(
    (await js(cdp, 'return document.activeElement?.id;')) === expectedId,
    `Expected focus on #${expectedId} after click`
  );

  for (const ch of text) {
    await cdp.send('Input.dispatchKeyEvent', { type: 'char', text: ch });
    await sleep(25);
    const active = await js(cdp, 'return document.activeElement?.id;');
    assert(active === expectedId, `Focus left #${expectedId} during typing '${ch}' (went to '${active}')`);
  }

  const value = await js(cdp, `return document.querySelector(${JSON.stringify(selector)}).value;`);
  assert(value === expectedFinalValue, `Expected #${expectedId} value '${expectedFinalValue}', got '${value}'`);
}

async function dispatchKey(cdp, key, code, keyCode, modifiers = 0) {
  await cdp.send('Input.dispatchKeyEvent', {
    type: 'keyDown',
    key,
    code,
    windowsVirtualKeyCode: keyCode,
    nativeVirtualKeyCode: keyCode,
    modifiers,
  });
  await cdp.send('Input.dispatchKeyEvent', {
    type: 'keyUp',
    key,
    code,
    windowsVirtualKeyCode: keyCode,
    nativeVirtualKeyCode: keyCode,
    modifiers,
  });
  await sleep(25);
}

async function main() {
  const profileDir = fs.mkdtempSync(path.join(os.tmpdir(), `libra-dialog-test-${MODE}-`));
  const serverArgs =
    MODE === 'dev'
      ? ['run', 'dev', '--', '--port', String(PORT), '--strictPort', '--host', '127.0.0.1']
      : ['run', 'preview', '--', '--port', String(PORT), '--strictPort', '--host', '127.0.0.1'];

  const server = spawn(NPM_CMD, serverArgs, {
    cwd: FRONTEND_DIR,
    shell: process.platform === 'win32',
    detached: process.platform !== 'win32',
    stdio: 'ignore',
  });
  const chromeArgs = [
    `--remote-debugging-port=${CDP_PORT}`,
    `--user-data-dir=${profileDir}`,
    '--headless=new',
    '--disable-gpu',
    '--no-first-run',
    '--no-default-browser-check',
    ...(process.platform === 'linux' ? ['--no-sandbox', '--disable-setuid-sandbox'] : []),
    'about:blank',
  ];
  const chrome = spawn(CHROME_PATH, chromeArgs, { stdio: 'ignore' });

  const consoleErrors = [];
  const pageExceptions = [];
  let studentsDb = [
    {
      id: 'stu-existing-1',
      name: 'Ananya Verma',
      email: 'ananya@example.test',
      studentCode: 'STU-2026-001',
      department: 'Computer Science',
      preferredCategories: ['Programming'],
      active: true,
    },
  ];
  let booksDb = [
    {
      book: {
        id: 'book-001',
        title: 'Effective Java',
        author: 'Joshua Bloch',
        category: 'Programming',
        isbn: '9780134685991',
        totalCopies: 5,
        availableCopies: 4,
        floor: '1',
        rack: 'PR-01',
        shelf: 'A',
        description: 'Best practices for Java.',
        tags: ['java'],
        archived: false,
      },
      matchType: 'EXACT',
    },
  ];
  let duplicateCheckTriggered = false;

  let cdp;
  try {
    for (let i = 0; i < 60; i++) {
      try {
        const res = await fetch(`${BASE_URL}/`);
        if (res.ok) break;
      } catch {}
      await sleep(250);
    }

    let page;
    for (let i = 0; i < 60; i++) {
      try {
        const list = await (await fetch(`http://127.0.0.1:${CDP_PORT}/json/list`)).json();
        page = list.find((t) => t.type === 'page');
        if (page) break;
      } catch {}
      await sleep(200);
    }
    if (!page) throw new Error('Chrome CDP unavailable');

    cdp = new Cdp(page.webSocketDebuggerUrl);
    await cdp.connect();
    await cdp.send('Page.enable');
    await cdp.send('Runtime.enable');
    await cdp.send('Emulation.setDeviceMetricsOverride', {
      width: 1440,
      height: 900,
      deviceScaleFactor: 1,
      mobile: false,
    });
    await cdp.send('Fetch.enable', { patterns: [{ urlPattern: `${BASE_URL}/api/*` }] });

    cdp.on('Runtime.consoleAPICalled', (p) => {
      if (p.type === 'error') consoleErrors.push(p.args.map((a) => a.value ?? a.description).join(' '));
    });
    cdp.on('Runtime.exceptionThrown', (p) => pageExceptions.push(p.exceptionDetails.text));

    cdp.on('Fetch.requestPaused', async (p) => {
      const u = new URL(p.request.url);
      let status = 200;
      let body = {};
      if (u.pathname === '/api/auth/csrf') {
        body = { token: 'reg-csrf-token', headerName: 'X-XSRF-TOKEN' };
      } else if (u.pathname === '/api/auth/me') {
        body = { id: 'lib-1', name: 'Meera Nair', email: 'librarian@example.test', role: 'LIBRARIAN', active: true };
      } else if (u.pathname === '/api/students' && p.request.method === 'GET') {
        body = { items: studentsDb, page: 0, size: 12, totalItems: studentsDb.length, totalPages: 1 };
      } else if (u.pathname === '/api/students' && p.request.method === 'POST') {
        const payload = JSON.parse(p.request.postData || '{}');
        if (payload.studentCode === 'STU-2026-001') {
          duplicateCheckTriggered = true;
          status = 409;
          body = { code: 'DUPLICATE_STUDENT_CODE', message: 'Student code STU-2026-001 already exists.' };
        } else {
          status = 201;
          const created = {
            id: `stu-${studentsDb.length + 1}`,
            name: payload.name,
            email: payload.email,
            studentCode: payload.studentCode,
            department: payload.department || '',
            preferredCategories: payload.preferredCategories || [],
            active: true,
          };
          studentsDb = [created, ...studentsDb];
          body = created;
        }
      } else if (u.pathname === '/api/books/summary') {
        body = { activeTitles: booksDb.length, archivedTitles: 0, totalCopies: 5, availableCopies: 4, onLoanCopies: 1, heldForCollectionCopies: 0 };
      } else if (u.pathname === '/api/books/categories') {
        body = ['Programming', 'Computer Science'];
      } else if (u.pathname === '/api/books' && p.request.method === 'GET') {
        body = { items: booksDb, page: 0, size: 12, totalItems: booksDb.length, totalPages: 1 };
      }
      await cdp.send('Fetch.fulfillRequest', {
        requestId: p.requestId,
        responseCode: status,
        responseHeaders: [{ name: 'Content-Type', value: 'application/json' }],
        body: Buffer.from(JSON.stringify(body)).toString('base64'),
      }).catch(() => {});
    });

    // 1. Navigate to Student Management
    await cdp.send('Page.navigate', { url: `${BASE_URL}/#/admin/students` });
    await waitFor(cdp, "document.body.innerText.includes('Ananya Verma')", 'Students list loaded');

    // 2. Open Add Student dialog and verify initial focus
    await js(cdp, `
      const btn = Array.from(document.querySelectorAll('button')).find(b => b.innerText.includes('Add student'));
      btn.focus();
      btn.click();
    `);
    await waitFor(cdp, "document.querySelector('#stu-name')", 'Add Student dialog open');
    await sleep(40);
    assert((await js(cdp, 'return document.activeElement?.id;')) === 'stu-name', 'Initial focus should land on #stu-name');

    // 3. Test required-field validation doesn't break focus
    await js(cdp, `Array.from(document.querySelectorAll('button')).find(b => b.innerText.trim() === 'Create student account').click();`);
    await waitFor(cdp, "document.body.innerText.includes('Full name is required.')", 'Validation errors shown');

    // 4. Enter full name, then click and type into EVERY remaining field without focus jumping back to #stu-name
    await typeAndVerifyFocus(cdp, '#stu-name', 'Priya Deshmukh', 'stu-name');
    await typeAndVerifyFocus(cdp, '#stu-dept', 'Computer Science', 'stu-dept');

    // Backspace, Delete, ArrowLeft middle-of-value editing & paste in #stu-dept
    await dispatchKey(cdp, 'Backspace', 'Backspace', 8);
    assert((await js(cdp, "return document.querySelector('#stu-dept').value;")) === 'Computer Scienc', 'Backspace edit');
    await dispatchKey(cdp, 'ArrowLeft', 'ArrowLeft', 37);
    await dispatchKey(cdp, 'Delete', 'Delete', 46);
    assert((await js(cdp, "return document.querySelector('#stu-dept').value;")) === 'Computer Scien', 'ArrowLeft + Delete edit');
    await cdp.send('Input.insertText', { text: 'ce' });
    await sleep(25);
    assert((await js(cdp, 'return document.activeElement?.id;')) === 'stu-dept', 'Focus stayed on #stu-dept after insertText');
    assert((await js(cdp, "return document.querySelector('#stu-dept').value;")) === 'Computer Science', 'Middle/end edit preserved');

    await typeAndVerifyFocus(cdp, '#stu-code', 'STU-2026-001', 'stu-code');
    await typeAndVerifyFocus(cdp, '#stu-email', 'priya.deshmukh@example.test', 'stu-email');
    await typeAndVerifyFocus(cdp, '#stu-password', 'StrongPass#2026', 'stu-password');
    await typeAndVerifyFocus(cdp, '#stu-cats', 'Programming, Mathematics', 'stu-cats');

    // Verify Name field remained completely untouched
    assert((await js(cdp, "return document.querySelector('#stu-name').value;")) === 'Priya Deshmukh', '#stu-name remained intact');

    // 5. Tab and Shift+Tab keyboard navigation inside dialog
    await js(cdp, "document.querySelector('#stu-name').focus();");
    await dispatchKey(cdp, 'Tab', 'Tab', 9, 0);
    assert((await js(cdp, 'return document.activeElement?.id;')) === 'stu-dept', 'Tab moved focus from #stu-name to #stu-dept');
    await dispatchKey(cdp, 'Tab', 'Tab', 9, 8 /* Shift */);
    assert((await js(cdp, 'return document.activeElement?.id;')) === 'stu-name', 'Shift+Tab moved focus back to #stu-name');

    // 6. Duplicate student code handling (409)
    await js(cdp, `Array.from(document.querySelectorAll('button')).find(b => b.innerText.trim() === 'Create student account').click();`);
    await waitFor(cdp, "document.body.innerText.includes('already exists')", 'Duplicate student error shown');
    assert(duplicateCheckTriggered, 'Duplicate check should have hit POST /api/students');

    // 7. Fix student code and submit successfully
    await js(cdp, `
      const code = document.querySelector('#stu-code');
      code.focus();
      code.select();
    `);
    await cdp.send('Input.insertText', { text: 'STU-2026-099' });
    await sleep(30);
    assert((await js(cdp, 'return document.activeElement?.id;')) === 'stu-code', 'Focus stayed on #stu-code');
    await js(cdp, `Array.from(document.querySelectorAll('button')).find(b => b.innerText.trim() === 'Create student account').click();`);
    await waitFor(cdp, "!document.querySelector('[role=\"dialog\"]') && document.body.innerText.includes('Priya Deshmukh')", 'Student created and list updated');

    // 8. Reopen Add Student dialog -> Escape closes & restores focus to trigger button
    await js(cdp, `
      const btn = Array.from(document.querySelectorAll('button')).find(b => b.innerText.includes('Add student'));
      btn.focus();
      btn.click();
    `);
    await waitFor(cdp, "document.querySelector('#stu-name')", 'Reopened Add Student dialog');
    await typeAndVerifyFocus(cdp, '#stu-dept', 'Mathematics', 'stu-dept');
    await dispatchKey(cdp, 'Escape', 'Escape', 27);
    await waitFor(cdp, "!document.querySelector('[role=\"dialog\"]')", 'Dialog closed via Escape');
    const restoredText = await js(cdp, 'return document.activeElement?.innerText || "";');
    assert(restoredText.includes('Add student'), `Expected focus restored to Add student button, got '${restoredText}'`);

    // 9. Edit Student dialog focus check
    await js(cdp, `Array.from(document.querySelectorAll('button')).find(b => b.innerText.includes('Edit profile')).click();`);
    await waitFor(cdp, "document.querySelector('#edit-stu-name')", 'Edit Student dialog open');
    await typeAndVerifyFocus(cdp, '#edit-stu-dept', ' Honors', 'edit-stu-dept', 'Computer Science Honors');
    await dispatchKey(cdp, 'Escape', 'Escape', 27);
    await waitFor(cdp, "!document.querySelector('[role=\"dialog\"]')", 'Edit Student dialog closed');

    // 10. Dark Mode & Mobile Viewport check on Admin Books (Add Book + Edit Shelf Location)
    await js(cdp, "localStorage.setItem('libra_theme', 'dark'); document.documentElement.dataset.theme = 'dark';");
    await cdp.send('Emulation.setDeviceMetricsOverride', { width: 375, height: 812, deviceScaleFactor: 2, mobile: true });
    await js(cdp, "window.location.hash = '#/admin/books';");
    await waitFor(cdp, "document.body.innerText.includes('Effective Java')", 'Admin Books loaded');
    await js(cdp, `Array.from(document.querySelectorAll('button')).find(b => b.innerText.includes('Add book')).click();`);
    await waitFor(cdp, "document.querySelector('#book-title')", 'Add Book dialog open');
    await typeAndVerifyFocus(cdp, '#book-author', 'Robert Martin', 'book-author');
    const overflow = await js(cdp, 'return document.documentElement.scrollWidth - window.innerWidth;');
    assert(overflow <= 2, `Unexpected mobile overflow: ${overflow}px`);

    assert(consoleErrors.length === 0, `Console errors: ${consoleErrors.join('; ')}`);
    assert(pageExceptions.length === 0, `Page exceptions: ${pageExceptions.join('; ')}`);

    console.log(`[PASS] dialog-focus-regression (${MODE}): all 10 scenarios passed (0 console errors, 0 exceptions)`);
  } finally {
    try { cdp?.close(); } catch {}
    try { chrome.kill('SIGTERM'); } catch {}
    try {
      if (process.platform !== 'win32' && server.pid) process.kill(-server.pid, 'SIGTERM');
      else server.kill('SIGTERM');
    } catch {}
    try { fs.rmSync(profileDir, { recursive: true, force: true }); } catch {}
  }
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
