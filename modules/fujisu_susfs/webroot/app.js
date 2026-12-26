/* FujiSU SUSFS webui. Bridge: ksu.* (KernelSU/MMRL webui standard). */
'use strict';

const MODDIR = '/data/adb/modules/fujisu_susfs';
const STATE = '/data/adb/fujisu_susfs';
const CONFIG = STATE + '/config.conf';
const RULES = STATE + '/rules';
const SUSFS = STATE + '/tools/susfs';
const STATUS = MODDIR + '/fujisu_status';
const EFFECTIVE = STATE + '/effective.conf';

let cbSeq = 0;
function sh(cmd) {
  return new Promise((resolve) => {
    const name = '__fuji_cb_' + (++cbSeq);
    window[name] = (code, stdout, stderr) => {
      delete window[name];
      resolve({ code, stdout, stderr });
    };
    ksu.exec(cmd, name);
  });
}
const syncSh = (cmd) => ksu.exec(cmd);
function toast(msg) { try { ksu.toast(msg); } catch (e) {} }
const esc = (s) => (s || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
const q = (sel) => document.querySelector(sel);

/* ---------------- tabs ---------------- */
document.querySelectorAll('.tab').forEach((tab) => {
  tab.addEventListener('click', () => {
    document.querySelectorAll('.tab').forEach((t) => t.classList.remove('active'));
    document.querySelectorAll('.panel').forEach((p) => p.classList.remove('active'));
    tab.classList.add('active');
    q('#panel-' + tab.dataset.tab).classList.add('active');
    if (tab.dataset.tab === 'status') loadStatus();
    if (tab.dataset.tab === 'controls') loadControls();
  });
});

/* ---------------- hero + status ---------------- */
function parseStatus() {
  const raw = syncSh(`cat ${STATUS} 2>/dev/null`).trim();
  if (!raw) return { state: 'Standby', mode: 'waiting guard', kmi: '-', susfs: 'guard off', shield: '-' };
  const parts = raw.split('|');
  return {
    state: parts[0] || 'Standby',
    mode: parts[1] || '-',
    kmi: parts[2] || '-',
    susfs: parts[3] || 'guard off',
    shield: parts[4] || '-',
  };
}

async function loadStatus() {
  const s = parseStatus();
  const active = s.state === 'Active';
  q('#state-dot').className = 'dot ' + (active ? 'on' : 'off');
  q('#hero-status').textContent = s.state;
  q('#chip-kmi').textContent = s.kmi;
  q('#chip-susfs').textContent = s.susfs;

  // The guard's uname hook can return an empty release for some root shells,
  // so read the original kernel string from procfs (immune to the hook).
  const kernel = (syncSh('cat /proc/sys/kernel/osrelease 2>/dev/null').trim()
    || syncSh('uname -r 2>/dev/null').trim()
    || '-');
  const enabled = syncSh(`[ -f ${MODDIR}/disable ] && echo no || echo yes`).trim();
  const features = syncSh(`${SUSFS} show enabled_features 2>/dev/null`).trim();
  const featureList = features
    ? features.replace(/CONFIG_KSU_SUSFS_/g, '').toLowerCase().replace(/_/g, ' ').replace(/[;,]+/g, ', ').replace(/,\s*$/, '')
    : '-';
  let counts = 0;
  for (const f of ['paths', 'paths_loop', 'maps', 'kstat', 'redirects']) {
    const body = syncSh(`cat ${RULES}/${f}.txt 2>/dev/null`);
    counts += body.split('\n').filter((l) => l.trim() && !l.trim().startsWith('#')).length;
  }
  const shieldLog = syncSh(`tail -n 1 ${STATE}/bully.log 2>/dev/null`).trim();
  const presented = syncSh(`cat ${STATE}/presented-release 2>/dev/null`).trim();

  const warnings = [];
  if (!active) warnings.push({ title: 'Guard module is not loaded', tag: 'WARNING', body: 'Enable the SUSFS guard switch in the FujiSU manager, then reboot. Rules cannot apply until the guard is in the kernel.' });
  if (enabled !== 'yes') warnings.push({ title: 'Module is disabled', tag: 'WARNING', body: 'Enable the module from the FujiSU manager module section.' });

  if (warnings.length) {
    q('#attention').hidden = false;
    q('#attention-card').innerHTML = warnings.map((w) => `
      <div class="att-title">${esc(w.title)} <span class="att-tag">${w.tag}</span></div>
      <div class="att-body">${esc(w.body)}</div>`).join('');
  } else {
    q('#attention').hidden = true;
  }

  const rows = [
    ['Guard source', s.mode],
    ['Load stage', 'Early, post-fs-data'],
    ['Kernel', kernel],
    ['SUSFS', active ? (s.susfs.replace('SUSFS ', '') + ' / GKI-LKM') : 'not loaded'],
    ['Features', features ? featureList : '-'],
    ['Rule lines', counts + ' in rule files'],
    ['Hidden mounts', 'guard-managed'],
    ['Shield', s.shield === 'shield on' ? 'Armed' : 'Off'],
    ['Module', enabled === 'yes' ? 'Enabled' : 'Disabled'],
  ];
  if (presented) rows.splice(2, 0, ['Presented uname', presented]);
  q('#status-rows').innerHTML = rows.map(([k, v]) => `
    <div class="row"><span class="row-key">${esc(k)}</span><span class="row-val mono">${esc(v)}</span></div>`).join('');

  q('#about-guard').textContent = active ? s.susfs : 'not loaded - enable in FujiSU manager';
  return s;
}

/* ---------------- checks ---------------- */
const CHECK_DEFS = [
  { id: 'guard', title: 'Guard module is loaded', kind: 'guard' },
  { id: 'enabled', title: 'Module is enabled', kind: 'flag', path: `${MODDIR}/disable`, invert: true },
  { id: 'selinux', title: 'SELinux is enforcing', kind: 'shell', cmd: 'getenforce', pass: (o) => o.trim() === 'Enforcing', note: (o) => o.trim() },
  { id: 'shield', title: 'Shield is armed', kind: 'flag', path: `${STATE}/shield.active` },
  { id: 'watchdog', title: 'Watchdog is running', kind: 'shell', cmd: `kill -0 $(cat ${STATE}/watchdog.pid 2>/dev/null) 2>/dev/null && echo alive`, pass: (o) => o.includes('alive') },
  { id: 'uname', title: 'Uname spoof is presented', kind: 'flag', path: `${STATE}/presented-release`, level: 'note' },
  { id: 'log', title: 'Kernel logging is off', kind: 'shell', cmd: `grep -q '^kernel_log=0' ${CONFIG} && echo quiet`, pass: (o) => o.includes('quiet'), miss: 'note', missTitle: 'Kernel logging is on' },
  { id: 'rules', title: 'Custom rules are staged', kind: 'shell', cmd: `wc -l ${RULES}/*.txt 2>/dev/null | tail -1 | awk '{print $1}'`, pass: (o) => parseInt(o) > 0, miss: 'note', missTitle: 'No custom rules staged' },
  { id: 'provider', title: 'No conflicting SUSFS provider', kind: 'shell', cmd: `lsmod 2>/dev/null | grep -c susfs || echo 0`, pass: (o) => parseInt(o) <= 1, miss: 'note', missTitle: 'Another susfs module is loaded' },
];

async function runChecks() {
  q('#btn-run-checks').disabled = true;
  const results = [];
  for (const c of CHECK_DEFS) {
    let level = 'pass', title = c.title, body = '';
    try {
      if (c.kind === 'guard') {
        const r = await sh(`${SUSFS} show version 2>/dev/null`);
        if (r.code === 0) { body = 'SUSFS ' + r.stdout.trim(); } else { level = 'warn'; title = 'Guard module is not loaded'; body = 'Enable the guard switch in the FujiSU manager and reboot.'; }
      } else if (c.kind === 'flag') {
        const exists = syncSh(`[ -f ${c.path} ] && echo yes`).includes('yes');
        if (c.invert ? exists : !exists) {
          level = c.level || 'warn';
          title = c.missTitle || c.title.replace(' is ', ' is NOT ');
        }
      } else {
        const out = await sh(c.cmd);
        const ok = out.code === 0 && c.pass(out.stdout);
        if (!ok) {
          level = c.miss || 'warn';
          if (c.missTitle) title = c.missTitle;
          body = (c.note ? c.note(out.stdout) : out.stdout).trim();
        } else if (c.note) {
          body = c.note(out.stdout).trim();
        }
      }
    } catch (e) {
      level = 'note'; body = 'check error: ' + e;
    }
    results.push({ level, title, body });
  }
  renderChecks(results);
  q('#btn-run-checks').disabled = false;
}

function renderChecks(results) {
  const n = { pass: 0, warn: 0, note: 0 };
  results.forEach((r) => n[r.level]++);
  const time = new Date().toLocaleTimeString();
  q('#checks-summary').textContent = `${n.warn} warning, ${n.pass} passed, ${n.note} notes at ${time}`;
  const badge = q('#checks-badge');
  badge.hidden = n.warn === 0;
  badge.textContent = n.warn;
  q('#checks-list').innerHTML = results.map((r) => `
    <div class="check-item ${r.level}">
      <div><div class="check-title">${esc(r.title)}</div>${r.body ? `<div class="check-body">${esc(r.body)}</div>` : ''}</div>
      <span class="check-tag">${r.level.toUpperCase()}</span>
    </div>`).join('');
}

/* ---------------- controls ---------------- */
function parseConf(text) {
  const map = {};
  (text || '').replace(/\r/g, '').split('\n').forEach((line) => {
    const m = line.match(/^([a-z_]+)=(.*)$/m);
    if (m) map[m[1]] = m[2].trim();
  });
  return map;
}

// The sync bridge in some managers returns only the LAST output line, so
// every multi-line read MUST go through the async callback path (full
// stdout). Single-line reads may keep using syncSh.
async function readFile(path) {
  const r = await sh(`cat ${path} 2>/dev/null`);
  return (r && r.stdout) || '';
}

async function loadControls() {
  // The engine writes the EFFECTIVE post-defaults state at boot; prefer it.
  const eff = parseConf(await readFile(EFFECTIVE));
  let map = eff;
  if (!Object.keys(eff).length) {
    const defaults = parseConf(await readFile(`${MODDIR}/defaults.conf`));
    const cfg = parseConf(await readFile(CONFIG));
    map = Object.assign({}, defaults, cfg);
  }
  const dbgEl = q('#ctrl-debug');
  if (dbgEl) dbgEl.textContent = `keys:${Object.keys(map).length} eff:${Object.keys(eff).length}`;
  document.querySelectorAll('[data-key]').forEach((el) => {
    el.checked = map[el.dataset.key] === '1';
  });
  q('#custom_kernel_release').value = map.custom_kernel_release || 'default';
  q('#custom_kernel_version').value = map.custom_kernel_version || 'default';
  q('#shield-log').textContent = syncSh(`tail -n 2 ${STATE}/bully.log 2>/dev/null`).trim() || 'no events';
  renderRuleFiles();
}

document.querySelectorAll('[data-key]').forEach((el) => {
  el.addEventListener('change', async () => {
    const key = el.dataset.key, val = el.checked ? '1' : '0';
    await sh(`for f in ${CONFIG} ${EFFECTIVE}; do touch $f; if grep -q '^${key}=' $f; then sed -i 's|^${key}=.*|${key}=${val}|' $f; else echo '${key}=${val}' >> $f; fi; done`);
    if (key === 'shield_enabled') {
      await sh(`if [ '${val}' = '1' ]; then touch ${STATE}/shield.active; else rm -f ${STATE}/shield.active; fi`);
    }
    toast(`${key.replace(/_/g, ' ')} ${el.checked ? 'on' : 'off'} - applies next boot`);
  });
});

q('#btn-custom-uname').addEventListener('click', async () => {
  const rel = q('#custom_kernel_release').value.trim() || 'default';
  const ver = q('#custom_kernel_version').value.trim() || 'default';
  for (const [k, v] of [['custom_kernel_release', rel], ['custom_kernel_version', ver]]) {
    await sh(`touch ${CONFIG}; if grep -q '^${k}=' ${CONFIG}; then sed -i 's|^${k}=.*|${k}=${v}|' ${CONFIG}; else echo '${k}=${v}' >> ${CONFIG}; fi`);
  }
  toast('Custom uname saved');
});

const RULE_FILES = [
  { name: 'paths', label: 'Hidden paths', hint: 'One path per line, add_sus_path' },
  { name: 'paths_loop', label: 'Hidden path loops', hint: 'One path per line, add_sus_path_loop' },
  { name: 'maps', label: 'Hidden maps', hint: 'One path per line, add_sus_map' },
  { name: 'kstat', label: 'Kstat spoof', hint: 'ino|dev|nlink|size|... pipe-separated fields' },
  { name: 'redirects', label: 'Open redirects', hint: 'target|fake|... pipe-separated fields' },
  { name: 'priority_uids', label: 'Priority UIDs', hint: 'Comma or line separated UIDs' },
];

async function renderRuleFiles() {
  const host = q('#rule-files');
  host.innerHTML = '';
  for (const rf of RULE_FILES) {
    const div = document.createElement('div');
    div.className = 'rule-file';
    div.innerHTML = `<div class="row"><span class="row-key">${rf.label}</span><span class="row-val mono" style="font-size:12px">${rf.hint}</span></div>`;
    const list = document.createElement('div');
    list.className = 'rule-list';
    const raw = await readFile(`${RULES}/${rf.name}.txt`);
    const lines = raw.split('\n').filter((l) => l.trim() && !l.trim().startsWith('#'));
    lines.forEach((line) => {
      const row = document.createElement('div');
      row.className = 'rule-line';
      row.innerHTML = `<span>${esc(line)}</span>`;
      const btn = document.createElement('button');
      btn.textContent = 'Remove';
      btn.addEventListener('click', async () => {
        await sh(`sed -i '\\|^${line.replace(/\|/g, '\\|')}\\$|d' ${RULES}/${rf.name}.txt 2>/dev/null`);
        renderRuleFiles();
        toast('Rule removed');
      });
      row.appendChild(btn);
      list.appendChild(row);
    });
    if (!lines.length) {
      const empty = document.createElement('div');
      empty.className = 'rule-line';
      empty.innerHTML = '<span style="color:var(--mono)">empty</span>';
      list.appendChild(empty);
    }
    const add = document.createElement('div');
    add.className = 'rule-add';
    const input = document.createElement('input');
    input.className = 'text-field';
    input.placeholder = rf.hint;
    const btn = document.createElement('button');
    btn.textContent = 'Add';
    btn.addEventListener('click', async () => {
      const v = input.value.trim();
      if (!v) return;
      await sh(`echo '${v.replace(/'/g, "'\\''")}' >> ${RULES}/${rf.name}.txt`);
      renderRuleFiles();
      toast('Rule added');
    });
    add.appendChild(input);
    add.appendChild(btn);
    div.appendChild(list);
    div.appendChild(add);
    host.appendChild(div);
  }
}

/* ---------------- buttons ---------------- */
q('#btn-refresh').addEventListener('click', () => loadStatus());
q('#btn-run-checks').addEventListener('click', () => runChecks());
q('#btn-report').addEventListener('click', async () => {
  const s = parseStatus();
  const report = [
    'FujiSU SUSFS report',
    `state: ${s.state} | mode: ${s.mode} | kmi: ${s.kmi} | ${s.susfs} | ${s.shield}`,
    `kernel: ${(syncSh('cat /proc/sys/kernel/osrelease 2>/dev/null').trim() || syncSh('uname -r 2>/dev/null').trim() || '-')}`,
    `guard: ${syncSh(`${SUSFS} show version 2>/dev/null`).trim() || 'not loaded'}`,
    `module enabled: ${syncSh(`[ -f ${MODDIR}/disable ] && echo no || echo yes`).trim()}`,
    '',
    (await readFile(`${STATE}/activity.log`)).split('\n').slice(-40).join('\n'),
  ].join('\n');
  try {
    await navigator.clipboard.writeText(report);
    toast('Report copied');
  } catch (e) {
    toast('Copy failed');
  }
});
q('#btn-logs').addEventListener('click', async () => {
  await sh(`{ echo "FujiSU SUSFS log report"; echo "kernel: \\$(uname -r)"; echo ""; cat ${STATE}/activity.log 2>/dev/null; echo ""; echo "--- bully log ---"; cat ${STATE}/bully.log 2>/dev/null; } > /sdcard/Download/fujisu_susfs_report.txt`);
  toast('Report saved to Download');
});

/* ---------------- init ---------------- */
(async () => {
  // visible build marker - proves which app.js the webview actually runs
  const hb = q('.hero-badge'); if (hb) hb.textContent = 'SuSFS+LKM/GKI · ui7';
  // module version: read live from module.prop, never hardcoded
  const v = (syncSh(`grep '^version=' ${MODDIR}/module.prop 2>/dev/null`) || '').replace(/^version=/, '').trim();
  if (v) {
    const chip = q('#chip-version'); if (chip) chip.textContent = 'v' + v;
    const about = q('#about-version'); if (about) about.textContent = 'v' + v;
  }
  const s = await loadStatus();
  q('#chip-susfs').textContent = s.susfs;
  runChecks();
})();
