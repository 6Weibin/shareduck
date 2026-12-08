'use strict';

/* ══════════════════════════════════════════════════════════════
   ShareDuck · macOS 风格概念稿
   前端模拟数据与交互，不连接真实后端
   ══════════════════════════════════════════════════════════════ */

const $ = (sel, root = document) => root.querySelector(sel);
const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));
const MB = 1024 * 1024;
const pad = (n) => String(n).padStart(2, '0');

const esc = (v) => String(v == null ? '' : v).replace(/[&<>"']/g, c => ({
  '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
}[c]));

function icon(name, size = 16, cls = '') {
  return '<svg class="ic ' + cls + '" width="' + size + '" height="' + size + '"><use href="#i-' + name + '"/></svg>';
}

function clamp(v, min, max) { return Math.max(min, Math.min(max, v)); }

function fmtSize(bytes) {
  const b = Number(bytes) || 0;
  if (b < 1024) return b + ' B';
  const kb = b / 1024;
  if (kb < 1024) return (kb < 10 ? kb.toFixed(1) : Math.round(kb)) + ' KB';
  const mb = kb / 1024;
  if (mb < 1024) return (mb < 10 ? mb.toFixed(1) : Math.round(mb)) + ' MB';
  return (mb / 1024).toFixed(2) + ' GB';
}

function fmtDate(iso) {
  const d = new Date(iso);
  const now = new Date();
  if (d.toDateString() === now.toDateString()) {
    return '今天 ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
  }
  return (d.getMonth() + 1) + '月' + d.getDate() + '日';
}

function timeNow() {
  const d = new Date();
  return pad(d.getHours()) + ':' + pad(d.getMinutes());
}

function extOf(name) {
  const p = String(name || '').split('.');
  return p.length > 1 ? p.pop().toLowerCase() : '';
}

function catOf(ext) {
  if (['png', 'jpg', 'jpeg', 'gif', 'webp', 'svg'].includes(ext)) return 'images';
  if (['pdf', 'doc', 'docx', 'txt', 'md', 'xls', 'xlsx', 'ppt', 'pptx'].includes(ext)) return 'documents';
  if (['mp4', 'mov', 'avi', 'mkv', 'webm'].includes(ext)) return 'videos';
  if (['zip', 'tar', 'gz', 'rar', '7z', 'bz2'].includes(ext)) return 'archives';
  return 'others';
}

const CAT = {
  images:    { label: '图片',   icon: 'image',     c1: '#5ee7a0', c2: '#0fb56f' },
  documents: { label: '文档',   icon: 'file-text', c1: '#7b8cff', c2: '#4a58e0' },
  videos:    { label: '视频',   icon: 'film',      c1: '#b58cff', c2: '#7c3aed' },
  archives:  { label: '压缩包', icon: 'archive',   c1: '#ffc46b', c2: '#f08c00' },
  others:    { label: '其他',   icon: 'file',      c1: '#a1a1aa', c2: '#6e6e73' }
};

const DEFAULT_EXTS = ['png','jpg','jpeg','gif','webp','svg','pdf','doc','docx','txt','md','xls','xlsx','ppt','pptx','mp4','mov','avi','mkv','webm','zip','tar','gz','rar','7z','bz2','json'];

const CURRENT_USER = '蒲维斌';
const app = {};

/* ── State ────────────────────────────────────────────────── */
const state = {
  theme: 'light',
  notifications: true,
  topZ: 20,
  activeApp: 'finder',
  role: null,
  loginAttempts: 0,
  loginLockUntil: 0,
  loginLockTimer: null,
  contextFileId: null,
  windows: {
    finder:    { open: true,  minimized: false, maximized: false, z: 10 },
    messages:  { open: false, minimized: false, maximized: false, z: 11 },
    activity:  { open: false, minimized: false, maximized: false, z: 12 },
    settings:  { open: false, minimized: false, maximized: false, z: 13 },
    about:     { open: false, minimized: false, maximized: false, z: 14 },
    quicklook: { open: false, minimized: false, maximized: false, z: 15 }
  },
  finder: { view: 'grid', category: 'all', query: '', selected: null },
  files: [],
  conversations: [],
  activeConv: 'li',
  activityTab: 'overview',
  settingsPane: 'files',
  allowedExts: DEFAULT_EXTS.slice(),
  inactiveDays: 15,
  adminPassword: 'admin123',
  blacklist: [
    { ip: '10.1.202.66', reason: '测试环境违规上传可执行文件', time: '11月28日' },
    { ip: '10.1.131.199', reason: '非授权设备，多次尝试访问', time: '12月1日' }
  ],
  quicklookId: null,
  uploadQueue: [],
  uploadTimer: null,
  metrics: { cpu: 34, mem: 62, disk: 74, netDown: 2.4, netUp: 0.6, heap: 46 },
  histories: { cpu: [], mem: [], disk: [], net: [] },
  nextFileId: 2000
};

/* ── Seed data ────────────────────────────────────────────── */
function mkFile(id, name, category, size, uploader, hoursAgo, scope, recipient) {
  return {
    id,
    name,
    category,
    size,
    uploader,
    uploadedAt: new Date(Date.now() - hoursAgo * 3600000).toISOString(),
    scope: scope || 'public',
    recipient: recipient || null,
    downloads: Math.floor(Math.random() * 18)
  };
}

function initData() {
  state.files = [
    mkFile(101, '产品需求文档_v3.2.pdf', 'documents', 2.46 * MB, '蒲维斌', 2),
    mkFile(102, '团队合照_2026年会.jpg', 'images', 5.8 * MB, '李工', 5),
    mkFile(103, '接口联调说明.md', 'documents', 86 * 1024, '陈晨', 26),
    mkFile(104, 'Q4销售数据.xlsx', 'documents', 1.2 * MB, '蒲维斌', 30, 'private', '李工'),
    mkFile(105, '项目复盘_1218.pptx', 'documents', 8.6 * MB, '王设计', 50),
    mkFile(106, '部署脚本.zip', 'archives', 340 * 1024, '张运维', 70),
    mkFile(107, '产品演示视频.mp4', 'videos', 128 * MB, '蒲维斌', 74),
    mkFile(108, '合同扫描件.pdf', 'documents', 12.4 * MB, '李工', 96, 'private', '蒲维斌'),
    mkFile(109, '会议纪要_1203.txt', 'documents', 12 * 1024, '陈晨', 96),
    mkFile(110, '首页设计稿导出.png', 'images', 3.1 * MB, '王设计', 110),
    mkFile(111, '测试用例_v6.xlsx', 'documents', 640 * 1024, '张运维', 116),
    mkFile(112, '历史工具安装包.exe', 'others', 24 * MB, '未知设备', 118)
  ];

  state.conversations = [
    {
      id: 'li', name: '李工', ip: '10.1.202.104', online: true, color: '#0f9d58', unread: 2,
      preview: '重点看华东区的同比。', time: '09:32',
      messages: [
        { from: 'them', text: '上次的销售数据我更新了一版，发你看看。', time: '09:28' },
        { from: 'me', text: '收到，我晚点对一下 Q4 汇总。', time: '09:30' },
        { from: 'them', file: { name: 'Q4销售数据_v2.xlsx', size: '1.4 MB', category: 'documents' }, time: '09:31' },
        { from: 'them', text: '重点看华东区的同比。', time: '09:32' }
      ]
    },
    {
      id: 'chen', name: '陈晨', ip: '10.1.131.88', online: false, color: '#5b6af0', unread: 0,
      preview: '接口文档我已经补到最新了。', time: '昨天',
      messages: [
        { from: 'them', text: '接口文档我已经补到最新了，主要改了预览和下载两个接口。', time: '昨天 17:20' },
        { from: 'me', text: '好，我明天联调时一起看。', time: '昨天 17:24' }
      ]
    },
    {
      id: 'wang', name: '王设计', ip: '10.1.131.15', online: false, color: '#af52de', unread: 0,
      preview: '首页视觉稿导出了，在共享里。', time: '周一',
      messages: [
        { from: 'them', text: '首页视觉稿导出了，放在共享空间里。', time: '周一 14:02' },
        { from: 'me', text: '看到了，整体方向没问题。', time: '周一 14:18' }
      ]
    },
    {
      id: 'zhang', name: '张运维', ip: '10.1.202.77', online: false, color: '#ff9f0a', unread: 1,
      preview: '部署脚本更新，记得先停服务。', time: '周一',
      messages: [
        { from: 'them', text: '部署脚本更新，记得先停服务再替换 jar。', time: '周一 10:06' },
        { from: 'them', file: { name: '部署脚本.zip', size: '340 KB', category: 'archives' }, time: '周一 10:07' }
      ]
    }
  ];

  state.histories.cpu = seedHistory(34, 7);
  state.histories.mem = seedHistory(62, 4);
  state.histories.disk = new Array(26).fill(74);
  state.histories.net = seedHistory(30, 10);
}

function seedHistory(base, spread, count = 26) {
  return Array.from({ length: count }, (_, i) =>
    clamp(base + Math.sin(i / 3) * spread + (Math.random() * 2 - 1) * spread * 0.7, 5, 95)
  );
}

/* ══════════════════════════════════════════════════════════════
   Window management
   ══════════════════════════════════════════════════════════════ */
const WIN_IDS = {
  finder: 'win-finder',
  messages: 'win-messages',
  activity: 'win-activity',
  settings: 'win-settings',
  about: 'win-about',
  quicklook: 'win-quicklook'
};

function winEl(name) { return document.getElementById(WIN_IDS[name]); }
function isVisible(name) {
  const w = state.windows[name];
  return !!(w && w.open && !w.minimized);
}

function updateDock() {
  $$('.dock-item[data-app]').forEach(item => {
    const appName = item.dataset.app;
    if (!state.windows[appName]) return;
    item.classList.toggle('open', state.windows[appName].open);
  });
}

function focusWindow(name) {
  if (!state.windows[name]) return;
  const win = winEl(name);
  if (!win) return;
  state.activeApp = name;
  state.windows[name].z = ++state.topZ;
  win.style.zIndex = state.windows[name].z;
  $$('.window').forEach(w => w.classList.remove('active'));
  win.classList.add('active');
  updateDock();
}

function topVisibleWindow() {
  return Object.keys(state.windows)
    .filter(name => isVisible(name))
    .sort((a, b) => state.windows[b].z - state.windows[a].z)[0] || null;
}

function focusTop() {
  const top = topVisibleWindow();
  if (top) focusWindow(top);
  else {
    state.activeApp = null;
    $$('.window').forEach(w => w.classList.remove('active'));
  }
}

function openWindow(name) {
  closeMenus();
  if ((name === 'activity' || name === 'settings') && state.role !== 'admin') {
    showLogin();
    return;
  }
  const w = state.windows[name];
  if (!w) return;
  w.open = true;
  w.minimized = false;
  const win = winEl(name);
  if (!win) return;
  win.classList.remove('hidden', 'minimized');
  if (name === 'finder') renderFinder();
  if (name === 'messages') renderMessages();
  if (name === 'activity') renderActivity();
  if (name === 'settings') renderSettings();
  if (name === 'quicklook') renderQuickLook();
  focusWindow(name);
  updateDock();
}

function closeWindow(name) {
  const w = state.windows[name];
  if (!w) return;
  w.open = false;
  w.minimized = false;
  w.maximized = false;
  const win = winEl(name);
  if (win) {
    win.classList.add('hidden');
    win.classList.remove('active', 'minimized', 'maximized');
    win.style.animation = '';
  }
  if (name === 'quicklook') state.quicklookId = null;
  if (state.activeApp === name) focusTop();
  updateDock();
}

function minimizeWindow(name) {
  const w = state.windows[name];
  if (!w || !w.open) return;
  w.minimized = true;
  const win = winEl(name);
  if (!win) return;
  win.classList.add('minimized');
  setTimeout(() => {
    if (state.windows[name].minimized) win.classList.add('hidden');
  }, 180);
  if (state.activeApp === name) focusTop();
}

function toggleMaximize(name) {
  const w = state.windows[name];
  if (!w || !w.open) return;
  if (name === 'about' || name === 'quicklook') return;
  w.maximized = !w.maximized;
  const win = winEl(name);
  if (!win) return;
  win.classList.toggle('maximized', w.maximized);
  focusWindow(name);
}

function bindWindowChrome() {
  $$('.window').forEach(win => {
    win.addEventListener('pointerdown', () => {
      const name = win.dataset.app;
      if (name && state.windows[name] && state.activeApp !== name) focusWindow(name);
    });
  });

  document.addEventListener('click', (e) => {
    const tl = e.target.closest('[data-tl]');
    if (!tl) return;
    const win = tl.closest('.window');
    if (!win) return;
    const name = win.dataset.app;
    if (tl.dataset.tl === 'close') closeWindow(name);
    if (tl.dataset.tl === 'min') minimizeWindow(name);
    if (tl.dataset.tl === 'max') toggleMaximize(name);
  });

  $$('[data-drag-handle]').forEach(handle => {
    handle.addEventListener('pointerdown', (e) => {
      if (e.button !== 0) return;
      if (e.target.closest('button,input,label,.search-field,.segmented,.window-controls')) return;
      const win = handle.closest('.window');
      if (!win) return;
      const name = win.dataset.app;
      if (state.windows[name].maximized) return;
      focusWindow(name);

      const rect = win.getBoundingClientRect();
      const baseLeft = rect.left;
      const baseTop = rect.top;
      let left = baseLeft;
      let top = baseTop;
      let raf = 0;
      let moved = false;
      win.style.animation = 'none';
      win.classList.add('dragging');
      win.style.willChange = 'transform';

      const startX = e.clientX;
      const startY = e.clientY;
      const paint = () => {
        raf = 0;
        win.style.transform = 'translate3d(' + (left - baseLeft) + 'px,' + (top - baseTop) + 'px,0)';
      };
      const move = (ev) => {
        left = clamp(baseLeft + (ev.clientX - startX), 0, window.innerWidth - 120);
        top = clamp(baseTop + (ev.clientY - startY), 28, window.innerHeight - 80);
        moved = true;
        if (!raf) raf = requestAnimationFrame(paint);
      };
      const end = () => {
        if (raf) {
          cancelAnimationFrame(raf);
          raf = 0;
        }
        if (moved) {
          win.style.left = left + 'px';
          win.style.top = top + 'px';
          win.style.width = rect.width + 'px';
          win.style.height = rect.height + 'px';
          win.style.right = 'auto';
          win.style.bottom = 'auto';
          win.style.margin = '0';
        }
        win.style.transform = '';
        win.style.willChange = '';
        win.classList.remove('dragging');
        handle.removeEventListener('pointermove', move);
        handle.removeEventListener('pointerup', end);
        handle.removeEventListener('pointercancel', end);
      };
      handle.setPointerCapture(e.pointerId);
      handle.addEventListener('pointermove', move);
      handle.addEventListener('pointerup', end);
      handle.addEventListener('pointercancel', end);
    });
  });

  $$('.dock-item[data-app]').forEach(item => {
    item.addEventListener('click', () => {
      const name = item.dataset.app;
      if (name === 'trash') {
        showNotification({ title: '废纸篓为空', body: '删除的文件会在这里保留 30 天。', app: 'finder' });
        return;
      }
      openWindow(name);
    });
  });

  const desktopShare = $('#desktop-share');
  if (desktopShare) desktopShare.addEventListener('click', () => openWindow('finder'));
}

/* ══════════════════════════════════════════════════════════════
   Finder
   ══════════════════════════════════════════════════════════════ */
const FINDER_TITLES = {
  all: '全部文件', mine: '我的上传', recent: '最近使用', private: '私享给我',
  images: '图片', documents: '文档', videos: '视频', archives: '压缩包', others: '其他'
};

function finderTitle() {
  if (state.finder.category === 'private' && state.role === 'admin') return '私享文件';
  return FINDER_TITLES[state.finder.category] || '全部文件';
}

function canAccessFile(f) {
  if (state.role === 'admin') return true;
  return f.scope !== 'private' || f.recipient === CURRENT_USER;
}

function visibleFiles() {
  return state.files.filter(canAccessFile);
}

function canDeleteFile(f) {
  if (!f) return false;
  return state.role === 'admin' || f.uploader === CURRENT_USER;
}

function getFinderFiles() {
  let list = visibleFiles();
  const cat = state.finder.category;
  if (cat === 'mine') list = list.filter(f => f.uploader === CURRENT_USER);
  else if (cat === 'recent') list = list.slice().sort((a, b) => new Date(b.uploadedAt) - new Date(a.uploadedAt)).slice(0, 6);
  else if (cat === 'private') list = list.filter(f => f.scope === 'private');
  else if (cat !== 'all') list = list.filter(f => f.category === cat);

  const q = state.finder.query.trim().toLowerCase();
  if (q) list = list.filter(f => f.name.toLowerCase().includes(q));
  return list.sort((a, b) => new Date(b.uploadedAt) - new Date(a.uploadedAt));
}

function fileById(id) {
  return state.files.find(f => f.id === Number(id)) || null;
}

function fileCardHtml(f) {
  const c = CAT[f.category] || CAT.others;
  const selected = state.finder.selected === f.id ? ' selected' : '';
  const play = f.category === 'videos'
    ? '<span class="thumb-play">' + icon('play', 13) + '</span>' : '';
  const lock = f.scope === 'private'
    ? '<span class="file-lock" title="私享">' + icon('lock', 10) + '</span>' : '';
  return '<div class="file-card' + selected + '" data-file-id="' + f.id + '">' +
    '<div class="file-thumb" style="background:linear-gradient(135deg,' + c.c1 + ',' + c.c2 + ')">' +
      icon(c.icon, 34) + play + lock +
    '</div>' +
    '<div class="file-name">' + esc(f.name) + '</div>' +
    '<div class="file-sub">' + fmtSize(f.size) + ' · ' + esc(f.uploader) + '</div>' +
  '</div>';
}

function fileRowHtml(f) {
  const c = CAT[f.category] || CAT.others;
  const selected = state.finder.selected === f.id ? ' selected' : '';
  return '<tr data-file-id="' + f.id + '" class="' + selected.trim() + '">' +
    '<td><div class="name-cell"><span class="mini-icon" style="background:linear-gradient(135deg,' + c.c1 + ',' + c.c2 + ')">' + icon(c.icon, 12) + '</span><span>' + esc(f.name) + '</span></div></td>' +
    '<td>' + fmtSize(f.size) + '</td>' +
    '<td>' + c.label + '</td>' +
    '<td>' + esc(f.uploader) + '</td>' +
    '<td>' + fmtDate(f.uploadedAt) + '</td>' +
    '<td>' + (f.scope === 'private' ? '私享' : '公开') + '</td>' +
  '</tr>';
}

function renderFinder() {
  const title = finderTitle();
  const titleEl = $('#finder-title');
  const subEl = $('#finder-sub');
  const pathEl = $('#finder-path');
  if (titleEl) titleEl.textContent = title;
  if (subEl) subEl.textContent = state.finder.category === 'all' ? 'ShareDuck · 共享空间' : 'ShareDuck · ' + title;
  if (pathEl) pathEl.textContent = title;

  const badge = $('#finder-admin-badge');
  if (badge) badge.classList.toggle('hidden', state.role !== 'admin');
  const privateLabel = $('#private-label');
  if (privateLabel) privateLabel.textContent = state.role === 'admin' ? '私享文件' : '私享给我';

  $$('.finder-sidebar [data-cat]').forEach(btn => {
    btn.classList.toggle('active', btn.dataset.cat === state.finder.category);
  });

  const visible = visibleFiles();
  const all = visible.length;
  const mine = visible.filter(f => f.uploader === CURRENT_USER).length;
  const counts = { all, mine, private: visible.filter(f => f.scope === 'private').length };
  Object.keys(CAT).forEach(k => { counts[k] = visible.filter(f => f.category === k).length; });
  $$('[data-count-cat]').forEach(el => {
    const key = el.dataset.countCat;
    if (counts[key] != null) el.textContent = counts[key];
  });

  const list = getFinderFiles();
  if (state.finder.selected != null && !list.some(f => f.id === state.finder.selected)) {
    state.finder.selected = null;
  }

  const grid = $('#finder-grid');
  const listWrap = $('#finder-list-wrap');
  const listBody = $('#finder-list');
  const empty = $('#finder-empty');
  const isGrid = state.finder.view === 'grid';

  if (grid) grid.classList.toggle('hidden', !isGrid);
  if (listWrap) listWrap.classList.toggle('hidden', isGrid);
  if (empty) empty.classList.toggle('hidden', list.length > 0);
  if (grid) grid.innerHTML = list.map(fileCardHtml).join('');
  if (listBody) listBody.innerHTML = list.map(fileRowHtml).join('');
  if (grid) grid.style.display = list.length && isGrid ? '' : 'none';
  if (listWrap) listWrap.style.display = list.length && !isGrid ? '' : 'none';

  const countEl = $('#finder-count');
  if (countEl) countEl.textContent = list.length + ' 个项目';

  $$('#view-toggle button').forEach(btn => {
    btn.classList.toggle('active', btn.dataset.view === state.finder.view);
  });

  updateFinderStatus();
  renderUploadAllowed();
}

function updateFinderStatus() {
  const list = getFinderFiles();
  const total = list.reduce((sum, f) => sum + f.size, 0);
  const left = $('#finder-status-left');
  const right = $('#finder-status-right');
  if (left) left.textContent = list.length + ' 个项目，' + fmtSize(total);
  if (right) {
    right.textContent = state.finder.selected != null && list.some(f => f.id === state.finder.selected)
      ? '已选择 1 个项目' : '在线 2 人';
  }
}

function applyFinderSelection() {
  $$('#finder-scroll [data-file-id]').forEach(el => {
    el.classList.toggle('selected', Number(el.dataset.fileId) === state.finder.selected);
  });
  updateFinderStatus();
}

function bindFinder() {
  const sidebar = $('.finder-sidebar');
  if (sidebar) {
    sidebar.addEventListener('click', (e) => {
      const item = e.target.closest('[data-cat]');
      if (item) {
        state.finder.category = item.dataset.cat;
        state.finder.query = '';
        state.finder.selected = null;
        const search = $('#finder-search');
        if (search) search.value = '';
        renderFinder();
        return;
      }
      if (e.target.closest('#open-messages-side')) openWindow('messages');
    });
  }

  const toggle = $('#view-toggle');
  if (toggle) {
    toggle.addEventListener('click', (e) => {
      const btn = e.target.closest('[data-view]');
      if (!btn) return;
      state.finder.view = btn.dataset.view;
      renderFinder();
    });
  }

  const search = $('#finder-search');
  if (search) {
    search.addEventListener('input', () => {
      state.finder.query = search.value;
      state.finder.selected = null;
      renderFinder();
    });
  }

  const scroll = $('#finder-scroll');
  if (scroll) {
    scroll.addEventListener('click', (e) => {
      const el = e.target.closest('[data-file-id]');
      if (!el) {
        state.finder.selected = null;
        applyFinderSelection();
        return;
      }
      state.finder.selected = Number(el.dataset.fileId);
      applyFinderSelection();
    });
    scroll.addEventListener('dblclick', (e) => {
      const el = e.target.closest('[data-file-id]');
      if (!el) return;
      state.finder.selected = Number(el.dataset.fileId);
      openQuickLook(state.finder.selected);
    });
    scroll.addEventListener('contextmenu', (e) => {
      const el = e.target.closest('[data-file-id]');
      if (!el) return;
      e.preventDefault();
      state.finder.selected = Number(el.dataset.fileId);
      applyFinderSelection();
      showContextMenu(e.clientX, e.clientY, state.finder.selected);
    });
    scroll.addEventListener('scroll', hideContextMenu, { passive: true });
  }

  const download = $('#finder-download');
  if (download) {
    download.addEventListener('click', () => {
      if (state.finder.selected != null) {
        const f = fileById(state.finder.selected);
        if (f) showNotification({ title: '开始下载', body: f.name + ' · ' + fmtSize(f.size), app: 'finder' });
      } else {
        showNotification({ title: '未选择文件', body: '先选择一个文件，再点下载。', app: 'finder' });
      }
    });
  }

  const upload = $('#finder-upload');
  if (upload) upload.addEventListener('click', openUploadSheet);

  const contextMenu = $('#context-menu');
  if (contextMenu) {
    contextMenu.addEventListener('click', (e) => {
      const item = e.target.closest('[data-ctx]');
      if (item) app.contextAction(item.dataset.ctx);
    });
  }

  bindUploadSheet();
}

function showContextMenu(x, y, fileId) {
  const file = fileById(fileId);
  const menu = $('#context-menu');
  if (!file || !menu) return;
  const allowed = canDeleteFile(file);
  menu.innerHTML =
    '<button class="context-item" data-ctx="quick"><span class="ci-left">' + icon('eye', 13) + '快速预览</span><span class="context-shortcut">Space</span></button>' +
    '<button class="context-item" data-ctx="download"><span class="ci-left">' + icon('download', 13) + '下载</span><span class="context-shortcut">⌘D</span></button>' +
    '<button class="context-item" data-ctx="copy"><span class="ci-left">' + icon('external', 13) + '复制链接</span></button>' +
    '<div class="context-sep"></div>' +
    '<button class="context-item danger ' + (allowed ? '' : 'disabled') + '" data-ctx="delete"><span class="ci-left">' + icon('trash', 13) + '删除文件</span><span class="context-shortcut">⌘⌫</span></button>';
  menu.classList.remove('hidden');
  const w = menu.offsetWidth || 196;
  const h = menu.offsetHeight || 140;
  menu.style.left = Math.min(x, window.innerWidth - w - 8) + 'px';
  menu.style.top = Math.min(y, window.innerHeight - h - 8) + 'px';
  state.contextFileId = file.id;
}

function hideContextMenu() {
  const menu = $('#context-menu');
  if (menu) menu.classList.add('hidden');
  state.contextFileId = null;
}

function deleteFile(id) {
  const file = fileById(id);
  if (!file) return;
  if (!canDeleteFile(file)) {
    showNotification({ title: '无法删除', body: '只能删除自己上传的文件。', app: 'finder' });
    return;
  }
  state.files = state.files.filter(f => f.id !== file.id);
  if (state.finder.selected === file.id) state.finder.selected = null;
  if (state.quicklookId === file.id) closeWindow('quicklook');
  hideContextMenu();
  renderFinder();
  showNotification({ title: '已删除', body: file.name, app: 'finder' });
}

app.contextAction = function (action) {
  const id = state.contextFileId;
  const file = fileById(id);
  hideContextMenu();
  if (!file) return;
  if (action === 'quick') openQuickLook(file.id);
  if (action === 'download') showNotification({ title: '开始下载', body: file.name + ' · ' + fmtSize(file.size), app: 'finder' });
  if (action === 'copy') showNotification({ title: '链接已复制', body: 'shareduck://files/' + file.id + '（演示）', app: 'finder' });
  if (action === 'delete') deleteFile(file.id);
};

app.deleteQuickLook = function () {
  if (state.quicklookId != null) deleteFile(state.quicklookId);
};

document.addEventListener('click', (e) => {
  if (!e.target.closest('#context-menu') && !e.target.closest('[data-file-id]')) hideContextMenu();
});
document.addEventListener('contextmenu', (e) => {
  if (!e.target.closest('[data-file-id]')) hideContextMenu();
});

/* ── Upload ───────────────────────────────────────────────── */
function openUploadSheet() {
  closeMenus();
  state.uploadQueue = [];
  const sheet = $('#upload-sheet');
  if (!sheet) return;
  const desc = $('#upload-desc');
  if (desc) {
    desc.textContent = state.role === 'admin'
      ? '文件进入公开共享区，保留 5 天，上传者显示为“超级管理员”。'
      : '文件进入公开共享区，保留 5 天，上传者显示为“蒲维斌”。';
  }
  sheet.classList.remove('hidden');
  renderUploadList();
  renderUploadAllowed();
}

function closeUploadSheet() {
  const sheet = $('#upload-sheet');
  if (sheet) sheet.classList.add('hidden');
  if (state.uploadTimer) {
    clearInterval(state.uploadTimer);
    state.uploadTimer = null;
  }
  state.uploadQueue = [];
}

function renderUploadAllowed() {
  const wrap = $('#upload-allowed');
  if (!wrap) return;
  const shown = state.allowedExts.slice(0, 11);
  wrap.innerHTML = shown.map(ext => '<span class="ext-chip">.' + esc(ext) + '</span>').join('') +
    (state.allowedExts.length > shown.length ? '<span class="ext-chip">+' + (state.allowedExts.length - shown.length) + '</span>' : '');
}

function addUploadFiles(fileList) {
  const files = Array.from(fileList || []);
  files.forEach(file => {
    const ext = extOf(file.name);
    let status = 'queued';
    let error = '';
    if (!ext) {
      status = 'error';
      error = '文件必须包含扩展名';
    } else if (!state.allowedExts.includes(ext)) {
      status = 'error';
      error = '不支持的文件类型（.' + ext + '）';
    }
    state.uploadQueue.push({
      name: file.name,
      size: file.size || 1024,
      ext,
      status,
      progress: 0,
      error
    });
  });
  renderUploadList();
}

function renderUploadList() {
  const wrap = $('#upload-list');
  if (!wrap) return;
  wrap.innerHTML = state.uploadQueue.map(item => {
    const c = CAT[catOf(item.ext)] || CAT.others;
    const isError = item.status === 'error';
    const isDone = item.status === 'done';
    return '<div class="upload-item">' +
      '<span class="u-ico" style="background:linear-gradient(135deg,' + c.c1 + ',' + c.c2 + ')">' + icon(c.icon, 14) + '</span>' +
      '<div class="u-main"><div class="u-name">' + esc(item.name) + '</div>' +
        (isError
          ? '<div class="u-error">' + esc(item.error) + '</div>'
          : '<div class="progress"><i style="width:' + item.progress + '%"></i></div>') +
      '</div>' +
      '<span class="u-state ' + (isDone ? 'done' : isError ? 'err' : '') + '">' +
        (isDone ? '已完成' : isError ? '已拒绝' : item.status === 'uploading' ? item.progress + '%' : '等待') +
      '</span>' +
    '</div>';
  }).join('');

  const btn = $('#upload-start');
  if (btn) {
    const queued = state.uploadQueue.filter(i => i.status === 'queued').length;
    const uploading = state.uploadQueue.some(i => i.status === 'uploading');
    btn.disabled = !queued || uploading;
    btn.textContent = uploading ? '上传中…' : '上传';
  }
}

function startUpload() {
  const queued = state.uploadQueue.filter(i => i.status === 'queued');
  if (!queued.length) return;
  queued.forEach(i => { i.status = 'uploading'; });
  renderUploadList();

  state.uploadTimer = setInterval(() => {
    let pending = false;
    state.uploadQueue.forEach(item => {
      if (item.status !== 'uploading') return;
      pending = true;
      item.progress = Math.min(100, item.progress + Math.round(8 + Math.random() * 16));
      if (item.progress >= 100) {
        item.status = 'done';
        addUploadedFile(item);
      }
    });
    renderUploadList();
    if (!pending) {
      clearInterval(state.uploadTimer);
      state.uploadTimer = null;
      const done = state.uploadQueue.filter(i => i.status === 'done').length;
      if (done) {
        showNotification({ title: '上传完成', body: done + ' 个文件已加入共享空间。', app: 'finder' });
        renderFinder();
        setTimeout(closeUploadSheet, 800);
      }
    }
  }, 180);
}

function addUploadedFile(item) {
  state.files.unshift({
    id: state.nextFileId++,
    name: item.name,
    category: catOf(item.ext),
    size: item.size,
    uploader: state.role === 'admin' ? '超级管理员' : CURRENT_USER,
    uploadedAt: new Date().toISOString(),
    scope: 'public',
    recipient: null,
    downloads: 0
  });
}

function bindUploadSheet() {
  const sheet = $('#upload-sheet');
  const drop = $('#upload-drop');
  const input = $('#upload-input');
  const close = $('#upload-close');
  const cancel = $('#upload-cancel');
  const demo = $('#upload-demo');
  const start = $('#upload-start');

  if (close) close.addEventListener('click', closeUploadSheet);
  if (cancel) cancel.addEventListener('click', closeUploadSheet);
  if (start) start.addEventListener('click', startUpload);

  if (drop && input) {
    drop.addEventListener('click', () => input.click());
    input.addEventListener('change', () => {
      addUploadFiles(input.files);
      input.value = '';
    });
    drop.addEventListener('dragover', (e) => {
      e.preventDefault();
      drop.classList.add('drag');
    });
    drop.addEventListener('dragleave', () => drop.classList.remove('drag'));
    drop.addEventListener('drop', (e) => {
      e.preventDefault();
      drop.classList.remove('drag');
      addUploadFiles(e.dataTransfer.files);
    });
  }

  if (demo) {
    demo.addEventListener('click', () => {
      addUploadFiles([
        { name: '设计规范_v2.pdf', size: 2.1 * MB },
        { name: '团队合照_2026.jpg', size: 4.8 * MB },
        { name: '旧版工具.exe', size: 12 * MB }
      ]);
    });
  }
}

/* ══════════════════════════════════════════════════════════════
   Quick Look
   ══════════════════════════════════════════════════════════════ */
function openQuickLook(id) {
  const file = fileById(id);
  if (!file) return;
  state.quicklookId = file.id;
  openWindow('quicklook');
  renderQuickLook();
}

function quickLookPreview(file) {
  const c = CAT[file.category] || CAT.others;
  const ext = extOf(file.name);
  if (file.category === 'images') {
    return '<div class="ql-media" style="background:linear-gradient(135deg,' + c.c1 + ',' + c.c2 + ')">' +
      icon('image', 48) + '<span>' + esc(file.name) + ' · ' + ext.toUpperCase() + '</span></div>';
  }
  if (file.category === 'videos') {
    return '<div class="ql-media dark">' + icon('play', 46) + '<span>视频预览 · ' + ext.toUpperCase() + '</span></div>';
  }
  if (ext === 'md' || ext === 'txt') {
    return '<div class="ql-paper">' +
      '<h1>接口联调说明</h1><div class="paper-sub">ShareDuck 项目组 · ' + fmtDate(file.uploadedAt) + '</div>' +
      '<h2>1. 背景与目标</h2><div class="line w90"></div><div class="line w80"></div><div class="line w60"></div>' +
      '<h2>2. 接口约定</h2><div class="mono">GET  /api/files\nPOST /api/files\nGET  /api/files/{id}/preview</div>' +
      '<h2>3. 联调注意事项</h2><div class="line w90"></div><div class="line w40"></div>' +
    '</div>';
  }
  if (ext === 'xls' || ext === 'xlsx') {
    return '<div class="ql-paper"><h1>' + esc(file.name.replace(/\.[^.]+$/, '')) + '</h1>' +
      '<div class="paper-sub">工作表：汇总</div>' +
      '<table class="ql-mini-table"><tr><th>区域</th><th>金额</th><th>同比</th></tr>' +
      '<tr><td>华东</td><td>1,284,000</td><td>+18%</td></tr>' +
      '<tr><td>华南</td><td>986,500</td><td>+9%</td></tr>' +
      '<tr><td>华北</td><td>742,300</td><td>-3%</td></tr>' +
      '<tr><td>西部</td><td>418,900</td><td>+24%</td></tr></table></div>';
  }
  if (ext === 'ppt' || ext === 'pptx') {
    return '<div class="ql-slide"><h1>项目复盘 · 2026</h1><p>关键进展 / 问题复盘 / 下一步计划</p></div>';
  }
  if (file.category === 'archives' || file.category === 'others') {
    return '<div class="ql-media" style="background:linear-gradient(135deg,' + c.c1 + ',' + c.c2 + ')">' +
      icon(c.icon, 48) + '<span>' + ext.toUpperCase() + ' 文件</span></div>';
  }
  return '<div class="ql-paper">' +
    '<h1>' + esc(file.name.replace(/\.[^.]+$/, '')) + '</h1>' +
    '<div class="paper-sub">' + fmtDate(file.uploadedAt) + ' · ' + fmtSize(file.size) + '</div>' +
    '<h2>摘要</h2><div class="line w90"></div><div class="line w80"></div><div class="line w90"></div><div class="line w60"></div>' +
    '<h2>正文</h2><div class="line w90"></div><div class="line w80"></div><div class="line w40"></div>' +
    '<div class="paper-sub" style="margin-top:16px">演示环境为占位预览，正式环境使用文件真实内容。</div>' +
  '</div>';
}

function renderQuickLook() {
  const file = fileById(state.quicklookId);
  if (!file) return;
  const title = $('#ql-title');
  if (title) title.textContent = file.name;
  const body = $('#quicklook-content');
  if (!body) return;
  const c = CAT[file.category] || CAT.others;
  const visibility = file.scope === 'private' ? '私享 → ' + (file.recipient || '') : '公开';
  const retention = file.scope === 'private' ? '保留 15 天' : '保留 5 天';
  const canDelete = canDeleteFile(file);
  body.innerHTML =
    '<div class="ql-preview">' + quickLookPreview(file) + '</div>' +
    '<div class="ql-meta">' +
      '<div><div class="ql-name">' + esc(file.name) + '</div>' +
        '<div class="ql-sub">' + fmtSize(file.size) + ' · ' + c.label + ' · ' + esc(file.uploader) + ' · ' + fmtDate(file.uploadedAt) + ' · ' + esc(visibility) + ' · ' + retention + '</div></div>' +
      '<div class="ql-actions">' +
        (canDelete ? '<button class="btn-ghost" style="color:var(--danger)" onclick="app.deleteQuickLook()">' + icon('trash', 13) + '删除</button>' : '') +
        '<button class="btn-ghost" onclick="app.downloadQuickLook()">' + icon('download', 13) + '下载</button>' +
      '</div>' +
    '</div>';
  const dl = $('#ql-download');
  if (dl) dl.onclick = () => app.downloadQuickLook();
}

app.downloadQuickLook = function () {
  const file = fileById(state.quicklookId);
  if (!file) return;
  showNotification({ title: '开始下载', body: file.name + ' · ' + fmtSize(file.size), app: 'finder' });
};

/* ══════════════════════════════════════════════════════════════
   Messages
   ══════════════════════════════════════════════════════════════ */
function conversationById(id) {
  return state.conversations.find(c => c.id === id) || null;
}

function renderConversations() {
  const list = $('#conv-list');
  if (!list) return;
  const q = ($('#msg-search') || {}).value || '';
  const filtered = state.conversations.filter(c =>
    !q || c.name.toLowerCase().includes(q.toLowerCase()) || c.preview.toLowerCase().includes(q.toLowerCase())
  );
  list.innerHTML = filtered.map(c => {
    const active = c.id === state.activeConv ? ' active' : '';
    return '<button class="conv-item' + active + '" data-conv="' + c.id + '">' +
      '<span class="conv-avatar" style="background:' + c.color + '">' + esc(c.name.slice(0, 1)) + '</span>' +
      '<span class="conv-main"><span class="conv-name">' + esc(c.name) + '</span>' +
        '<span class="conv-preview">' + esc(c.preview) + '</span></span>' +
      '<span class="conv-side"><span class="conv-time">' + esc(c.time) + '</span>' +
        (c.unread ? '<span class="conv-badge">' + c.unread + '</span>' : '') + '</span>' +
    '</button>';
  }).join('');

  const totalUnread = state.conversations.reduce((sum, c) => sum + c.unread, 0);
  const badge = $('#open-messages-side .side-badge');
  if (badge) {
    badge.textContent = totalUnread;
    badge.style.display = totalUnread ? '' : 'none';
  }
}

function renderChat() {
  const conv = conversationById(state.activeConv);
  const header = $('#chat-header');
  const messages = $('#chat-messages');
  if (!conv || !header || !messages) return;

  header.innerHTML =
    '<span class="conv-avatar" style="background:' + conv.color + '">' + esc(conv.name.slice(0, 1)) + '</span>' +
    '<div class="chat-head-main"><div class="chat-head-name">' + esc(conv.name) + '</div>' +
      '<div class="chat-head-sub">' + (conv.online ? '<span class="online-dot"></span>在线' : '离线') + ' · ' + esc(conv.ip) + '</div></div>';

  let html = '<div class="chat-date">今天</div>';
  conv.messages.forEach(m => {
    const mine = m.from === 'me';
    let body;
    if (m.file) {
      const c = CAT[m.file.category] || CAT.others;
      body = '<div class="file-bubble">' +
        '<span class="fb-ico" style="background:linear-gradient(135deg,' + c.c1 + ',' + c.c2 + ')">' + icon(c.icon, 15) + '</span>' +
        '<span class="fb-main"><span class="fb-name">' + esc(m.file.name) + '</span>' +
          '<span class="fb-size">' + esc(m.file.size) + '</span></span>' +
        '<button class="fb-dl" data-download="' + esc(m.file.name) + '" title="下载">' + icon('download', 14) + '</button>' +
      '</div>';
    } else {
      body = '<div class="bubble">' + esc(m.text) + '</div>';
    }
    html += '<div class="msg ' + (mine ? 'me' : 'them') + '">' + body +
      '<div class="msg-time">' + esc(m.time || '') + '</div></div>';
  });
  messages.innerHTML = html;
  messages.scrollTop = messages.scrollHeight;
}

function renderMessages() {
  renderConversations();
  renderChat();
}

function sendChatMessage() {
  const conv = conversationById(state.activeConv);
  const input = $('#chat-input');
  if (!conv || !input) return;
  const text = input.value.trim();
  if (!text) return;
  conv.messages.push({ from: 'me', text, time: timeNow() });
  conv.preview = text;
  conv.time = '刚刚';
  input.value = '';
  renderConversations();
  renderChat();
  input.focus();
}

function bindMessages() {
  const list = $('#conv-list');
  if (list) {
    list.addEventListener('click', (e) => {
      const item = e.target.closest('[data-conv]');
      if (!item) return;
      state.activeConv = item.dataset.conv;
      const conv = conversationById(state.activeConv);
      if (conv) conv.unread = 0;
      renderMessages();
    });
  }

  const search = $('#msg-search');
  if (search) search.addEventListener('input', renderConversations);

  const send = $('#chat-send');
  if (send) send.addEventListener('click', sendChatMessage);

  const input = $('#chat-input');
  if (input) {
    input.addEventListener('keydown', (e) => {
      if (e.key === 'Enter' && !e.shiftKey) {
        e.preventDefault();
        sendChatMessage();
      }
    });
  }

  const messages = $('#chat-messages');
  if (messages) {
    messages.addEventListener('click', (e) => {
      const btn = e.target.closest('[data-download]');
      if (!btn) return;
      showNotification({ title: '开始下载', body: btn.dataset.download, app: 'finder' });
    });
  }

  const compose = $('#compose-btn');
  if (compose) {
    compose.addEventListener('click', () => {
      showNotification({ title: '新消息', body: '演示环境：直接从左侧选择会话即可。', app: 'messages' });
    });
  }
}

/* ══════════════════════════════════════════════════════════════
   Activity Monitor
   ══════════════════════════════════════════════════════════════ */
function sparkPoints(history) {
  const w = 120;
  const h = 32;
  const len = history.length;
  if (!len) return '';
  if (len === 1) return '0,' + (h - history[0] / 100 * h);
  return history.map((v, i) => {
    const x = (i / (len - 1) * w).toFixed(1);
    const y = (h - clamp(v, 0, 100) / 100 * h).toFixed(1);
    return x + ',' + y;
  }).join(' ');
}

function sparkSvg(id, color) {
  return '<svg class="am-spark" viewBox="0 0 120 32" preserveAspectRatio="none">' +
    '<polyline id="spark-' + id + '" points="' + sparkPoints(state.histories[id]) + '" style="stroke:' + color + '"/>' +
  '</svg>';
}

function renderActivity() {
  const tabs = $$('#activity-tabs button');
  tabs.forEach(btn => btn.classList.toggle('active', btn.dataset.tab === state.activityTab));
  const updated = $('#activity-updated');
  if (updated) updated.textContent = '更新于 ' + timeNow();

  const content = $('#activity-content');
  if (!content) return;
  if (state.activityTab === 'overview') content.innerHTML = activityOverviewHtml();
  else if (state.activityTab === 'storage') content.innerHTML = activityStorageHtml();
  else content.innerHTML = activityServiceHtml();
}

function activityOverviewHtml() {
  const m = state.metrics;
  const net = m.netDown + m.netUp;
  const procs = [
    { name: 'java · ShareDuckServer', pid: 18842, cpu: '12.4', mem: '1.2 GB', threads: 42, color: '#5b6af0', icon: 'pulse', id: 'java' },
    { name: 'h2 · 数据库引擎', pid: 18863, cpu: '2.1', mem: '320 MB', threads: 18, color: '#0fb56f', icon: 'hard-drive' },
    { name: 'nginx', pid: 1201, cpu: '0.3', mem: '18 MB', threads: 4, color: '#f08c00', icon: 'external' },
    { name: 'sshd', pid: 986, cpu: '0.1', mem: '8 MB', threads: 1, color: '#6e6e73', icon: 'lock' }
  ];

  return '' +
  '<div class="am-metric-grid">' +
    '<div class="am-metric"><div class="am-label">' + icon('pulse', 12) + 'CPU</div>' +
      '<div class="am-value"><span id="am-cpu">' + Math.round(m.cpu) + '</span><small>%</small></div>' + sparkSvg('cpu', '#007aff') + '</div>' +
    '<div class="am-metric"><div class="am-label">' + icon('hard-drive', 12) + '内存</div>' +
      '<div class="am-value"><span id="am-mem">' + Math.round(m.mem) + '</span><small>%</small></div>' + sparkSvg('mem', '#30b0c7') + '</div>' +
    '<div class="am-metric"><div class="am-label">' + icon('archive', 12) + '磁盘</div>' +
      '<div class="am-value"><span id="am-disk">' + Math.round(m.disk) + '</span><small>%</small></div>' + sparkSvg('disk', '#ff9f0a') + '</div>' +
    '<div class="am-metric"><div class="am-label">' + icon('pulse', 12) + '网络</div>' +
      '<div class="am-value"><span id="am-net">' + net.toFixed(1) + '</span><small>MB/s</small></div>' + sparkSvg('net', '#af52de') + '</div>' +
  '</div>' +

  '<div class="am-section">' +
    '<div class="am-section-head">系统信息 <span>本机</span></div>' +
    '<div class="am-info-grid">' +
      amInfo('主机名', 'fileshare-demo-01') + amInfo('操作系统', 'Ubuntu 22.04.4 LTS') +
      amInfo('芯片', 'Intel Xeon E5-2680 v4') + amInfo('内存', '16 GB') +
      amInfo('运行时长', '18 天 6 小时') + amInfo('Java', '17.0.10') +
    '</div>' +
  '</div>' +

  '<div class="am-section">' +
    '<div class="am-section-head">进程 <span>按 CPU 排序</span></div>' +
    '<table class="am-table"><thead><tr><th>进程名称</th><th>PID</th><th>% CPU</th><th>内存</th><th>线程</th></tr></thead><tbody>' +
      procs.map(p => '<tr><td><div class="proc-name"><span class="proc-ico" style="background:' + p.color + '">' + icon(p.icon, 11) + '</span>' + esc(p.name) + '</div></td>' +
        '<td>' + p.pid + '</td><td' + (p.id === 'java' ? ' id="am-proc-cpu"' : '') + '>' + p.cpu + '</td><td>' + p.mem + '</td><td>' + p.threads + '</td></tr>').join('') +
    '</tbody></table>' +
  '</div>' +

  '<div class="am-note">' + icon('info', 13) +
    '<div>指标每 3 秒刷新；仅展示当前快照，不写入数据库、不保留历史。</div>' +
  '</div>';
}

function amInfo(k, v) {
  return '<div class="am-info"><span class="k">' + k + '</span><span class="v">' + v + '</span></div>';
}

function activityStorageHtml() {
  const totalSize = state.files.reduce((s, f) => s + f.size, 0);
  const publicCount = state.files.filter(f => f.scope === 'public').length;
  const privateCount = state.files.length - publicCount;
  const today = new Date().toDateString();
  const todayCount = state.files.filter(f => new Date(f.uploadedAt).toDateString() === today).length;
  const cats = Object.keys(CAT).map(key => {
    const list = state.files.filter(f => f.category === key);
    return { key, ...CAT[key], count: list.length, size: list.reduce((s, f) => s + f.size, 0) };
  });
  return '' +
  '<div class="am-section" style="margin-top:0">' +
    '<div class="am-section-head">文件存储 <span>按数据库记录汇总</span></div>' +
    '<div style="padding:13px">' +
      '<div class="am-storage-hero"><div><div class="am-storage-big">' + fmtSize(totalSize) + '</div>' +
        '<div class="am-storage-sub">' + state.files.length + ' 个文件 · 公开 ' + publicCount + ' · 私享 ' + privateCount + '</div></div>' +
        '<div class="am-storage-meta"><span>今日上传 <b>' + todayCount + '</b></span><span>在线用户 <b>2</b></span></div></div>' +
      '<div class="am-cat-list">' + cats.map(c => {
        const pct = totalSize ? c.size / totalSize * 100 : 0;
        return '<div class="am-cat-row"><span class="am-cat-name"><i style="background:' + c.color + '"></i>' + c.label + '</span>' +
          '<span class="am-cat-count">' + c.count + ' 个</span>' +
          '<div class="am-cat-bar"><i style="width:' + pct.toFixed(1) + '%;background:' + c.color + '"></i></div>' +
          '<span class="am-cat-size">' + fmtSize(c.size) + '</span></div>';
      }).join('') + '</div>' +
    '</div>' +
  '</div>' +
  '<div class="am-note">' + icon('info', 13) +
    '<div>占用空间按文件的 size_bytes 汇总，不含文件系统块开销；与磁盘“已用空间”不是同一口径。</div>' +
  '</div>';
}

function activityServiceHtml() {
  const rows = [
    ['应用版本', 'v1.4.0'], ['服务端口', '8080'],
    ['Spring Profile', 'prod'], ['运行时长', '18 天 6 小时'],
    ['上传目录', '/opt/fileshare/data/uploads'], ['数据库', 'H2 文件模式 · ./data/fileshare'],
    ['单文件上限', '2 GB'], ['文件保留', '公开 5 天 / 私享 15 天'],
    ['清理任务', '每 60 秒 · 单批 100'], ['管理员入口', '/admin · 已启用'],
    ['上传类型', state.allowedExts.length + ' 种'], ['不活跃用户', state.inactiveDays + ' 天']
  ];
  return '' +
  '<div class="am-section" style="margin-top:0">' +
    '<div class="am-section-head">服务与部署 <span>当前生效配置</span></div>' +
    '<div class="am-service-grid">' + rows.map(r =>
      '<div class="am-service-row"><span class="k">' + r[0] + '</span><span class="v">' + esc(r[1]) + '</span></div>'
    ).join('') + '</div>' +
  '</div>' +
  '<div class="am-note">' + icon('info', 13) +
    '<div>监控页只读，不提供重启服务、清理文件或修改配置的操作。</div>' +
  '</div>';
}

function tickActivity() {
  if (!isVisible('activity') || state.activityTab !== 'overview' || document.hidden) return;
  const m = state.metrics;
  const jitter = (r) => (Math.random() * 2 - 1) * r;
  m.cpu = clamp(m.cpu + jitter(4), 14, 86);
  m.mem = clamp(m.mem + jitter(1), 52, 78);
  m.netDown = clamp(m.netDown + jitter(0.5), 0.4, 5.2);
  m.netUp = clamp(m.netUp + jitter(0.15), 0.1, 1.4);

  state.histories.cpu.push(m.cpu); state.histories.cpu.shift();
  state.histories.mem.push(m.mem); state.histories.mem.shift();
  state.histories.net.push(clamp((m.netDown + m.netUp) * 10, 4, 90)); state.histories.net.shift();

  const cpu = $('#am-cpu'); if (cpu) cpu.textContent = Math.round(m.cpu);
  const mem = $('#am-mem'); if (mem) mem.textContent = Math.round(m.mem);
  const net = $('#am-net'); if (net) net.textContent = (m.netDown + m.netUp).toFixed(1);
  const proc = $('#am-proc-cpu'); if (proc) proc.textContent = (8 + Math.random() * 8).toFixed(1);

  const sc = $('#spark-cpu'); if (sc) sc.setAttribute('points', sparkPoints(state.histories.cpu));
  const sm = $('#spark-mem'); if (sm) sm.setAttribute('points', sparkPoints(state.histories.mem));
  const sn = $('#spark-net'); if (sn) sn.setAttribute('points', sparkPoints(state.histories.net));

  const updated = $('#activity-updated');
  if (updated) updated.textContent = '更新于 ' + timeNow();
}

function bindActivity() {
  const tabs = $('#activity-tabs');
  if (tabs) {
    tabs.addEventListener('click', (e) => {
      const btn = e.target.closest('[data-tab]');
      if (!btn) return;
      state.activityTab = btn.dataset.tab;
      renderActivity();
    });
  }
  const top = $('#open-activity-top');
  if (top) top.addEventListener('click', () => openWindow('activity'));
}

/* ══════════════════════════════════════════════════════════════
   Settings
   ══════════════════════════════════════════════════════════════ */
function renderSettings() {
  $$('.settings-sidebar [data-pane]').forEach(btn => {
    btn.classList.toggle('active', btn.dataset.pane === state.settingsPane);
  });
  const content = $('#settings-content');
  if (!content) return;
  if (state.settingsPane === 'files') content.innerHTML = settingsFilesHtml();
  else if (state.settingsPane === 'users') content.innerHTML = settingsUsersHtml();
  else content.innerHTML = settingsSecurityHtml();
}

function settingsFilesHtml() {
  return '' +
  '<h2 class="settings-title">文件策略</h2>' +
  '<p class="settings-desc">控制哪些文件可以进入共享空间，以及文件会保留多久。</p>' +
  '<div class="settings-group">' +
    '<div class="settings-row"><div><div class="k">允许上传的类型</div><div class="d">对公开上传、私享发送、管理员上传统一生效</div></div>' +
      '<span class="v">' + state.allowedExts.length + ' 种</span></div>' +
    '<div class="chip-row">' + state.allowedExts.map(ext =>
      '<span class="ext-chip-edit">.' + esc(ext) + '<button onclick="app.removeExt(\'' + esc(ext) + '\')" aria-label="移除">' + icon('x', 10) + '</button></span>'
    ).join('') + '</div>' +
    '<div class="inline-form"><input id="ext-input" class="text-input" placeholder="输入扩展名，如 pdf" onkeydown="if(event.key===\'Enter\'){event.preventDefault();app.addExt()}">' +
      '<button class="btn-ghost" onclick="app.addExt()">添加</button></div>' +
  '</div>' +
  '<div class="settings-group">' +
    '<div class="settings-row"><span class="k">公开文件保留</span><span class="v">5 天</span></div>' +
    '<div class="settings-row"><span class="k">私享文件保留</span><span class="v">15 天</span></div>' +
    '<div class="settings-row"><span class="k">单文件上限</span><span class="v">2 GB</span></div>' +
  '</div>' +
  '<div class="settings-actions">' +
    '<button class="btn-ghost" onclick="app.resetExts()">恢复默认</button>' +
    '<button class="btn-accent" onclick="app.saveExts()">保存</button>' +
  '</div>';
}

function settingsUsersHtml() {
  return '' +
  '<h2 class="settings-title">用户与访问</h2>' +
  '<p class="settings-desc">超过有效期未活动的用户会从列表移除；再次访问会自动恢复。</p>' +
  '<div class="settings-group">' +
    '<div class="settings-row"><div><div class="k">不活跃用户有效期</div><div class="d">当前生效：<span id="days-current">' + state.inactiveDays + '</span> 天</div></div>' +
      '<div class="stepper"><button onclick="app.stepDays(-1)">−</button><input id="days-input" type="number" min="1" max="365" value="' + state.inactiveDays + '"><button onclick="app.stepDays(1)">＋</button></div></div>' +
  '</div>' +
  '<div class="settings-actions" style="margin-top:-4px"><button class="btn-accent" onclick="app.saveDays()">保存有效期</button></div>' +
  '<div class="settings-group">' +
    '<div class="settings-row"><span class="k">黑名单</span><span class="v">' + state.blacklist.length + ' 个 IP</span></div>' +
    (state.blacklist.length ? state.blacklist.map(b =>
      '<div class="list-row"><div class="lr-main"><div class="lr-title">' + esc(b.ip) + '</div>' +
        '<div class="lr-sub">' + esc(b.reason) + ' · ' + esc(b.time) + '</div></div>' +
        '<button class="remove-btn" onclick="app.removeBlacklist(\'' + esc(b.ip) + '\')">移出</button></div>'
    ).join('') : '<div class="empty-list">暂无黑名单记录</div>') +
    '<div class="inline-form" style="padding-top:8px"><input id="bl-ip" class="text-input" placeholder="IP 地址" style="max-width:150px">' +
      '<input id="bl-reason" class="text-input" placeholder="原因（选填）">' +
      '<button class="btn-ghost" onclick="app.addBlacklist()">添加</button></div>' +
  '</div>';
}

function settingsSecurityHtml() {
  return '' +
  '<h2 class="settings-title">管理员安全</h2>' +
  '<p class="settings-desc">修改后其他已登录会话立即失效。演示环境当前密码为 ' + esc(state.adminPassword) + '。</p>' +
  '<div class="settings-group">' +
    '<div class="password-grid">' +
      '<div><label>当前密码</label><input id="pw-current" class="text-input" type="password" placeholder="输入当前密码"></div>' +
      '<div><label>新密码</label><input id="pw-new" class="text-input" type="password" placeholder="8–64 位，含字母和数字"></div>' +
      '<div><label>确认新密码</label><input id="pw-confirm" class="text-input" type="password" placeholder="再次输入"></div>' +
    '</div>' +
  '</div>' +
  '<div class="settings-actions" style="margin-top:-4px"><button class="btn-accent" onclick="app.savePassword()">更新密码</button></div>' +
  '<div class="settings-group">' +
    '<div class="settings-row"><span class="k">管理员入口</span><span class="v">/admin · 已启用</span></div>' +
    '<div class="settings-row"><span class="k">会话有效期</span><span class="v">2 小时空闲 / 12 小时绝对</span></div>' +
    '<div class="settings-row"><span class="k">登录保护</span><span class="v">5 次失败锁定 15 分钟</span></div>' +
  '</div>';
}

function bindSettings() {
  const sidebar = $('.settings-sidebar');
  if (sidebar) {
    sidebar.addEventListener('click', (e) => {
      const item = e.target.closest('[data-pane]');
      if (item) {
        state.settingsPane = item.dataset.pane;
        renderSettings();
        return;
      }
      if (e.target.closest('#open-activity-side')) openWindow('activity');
    });
  }
}

app.addExt = function () {
  const input = $('#ext-input');
  if (!input) return;
  const v = input.value.trim().toLowerCase().replace(/^\.+/, '');
  if (!v) return;
  if (!/^[a-z0-9]{1,12}$/.test(v)) {
    showNotification({ title: '无法添加', body: '扩展名只能是 1–12 位字母或数字。', app: 'finder' });
    return;
  }
  if (state.allowedExts.includes(v)) {
    showNotification({ title: '类型已存在', body: '.' + v + ' 已在白名单中。', app: 'finder' });
    return;
  }
  state.allowedExts.push(v);
  state.allowedExts.sort();
  renderSettings();
  renderUploadAllowed();
  setTimeout(() => { const el = $('#ext-input'); if (el) el.focus(); }, 0);
};

app.removeExt = function (ext) {
  if (state.allowedExts.length <= 1) {
    showNotification({ title: '无法移除', body: '至少保留 1 种文件类型。', app: 'finder' });
    return;
  }
  state.allowedExts = state.allowedExts.filter(e => e !== ext);
  renderSettings();
  renderUploadAllowed();
};

app.resetExts = function () {
  state.allowedExts = DEFAULT_EXTS.slice();
  renderSettings();
  renderUploadAllowed();
  showNotification({ title: '已恢复默认', body: '文件类型列表已恢复为初始值。', app: 'finder' });
};

app.saveExts = function () {
  showNotification({ title: '文件策略已保存', body: '当前允许 ' + state.allowedExts.length + ' 种文件类型，立即生效。', app: 'finder' });
};

app.stepDays = function (delta) {
  const input = $('#days-input');
  if (!input) return;
  let v = parseInt(input.value, 10);
  if (isNaN(v)) v = state.inactiveDays;
  v = clamp(v + delta, 1, 365);
  input.value = v;
  const label = $('#days-current');
  if (label) label.textContent = v;
};

app.saveDays = function () {
  const input = $('#days-input');
  const v = parseInt(input ? input.value : '', 10);
  if (isNaN(v) || v < 1 || v > 365) {
    showNotification({ title: '保存失败', body: '请输入 1–365 之间的整数天数。', app: 'finder' });
    return;
  }
  state.inactiveDays = v;
  renderSettings();
  showNotification({ title: '有效期已保存', body: '不活跃用户有效期已调整为 ' + v + ' 天。', app: 'finder' });
};

app.addBlacklist = function () {
  const ipInput = $('#bl-ip');
  const reasonInput = $('#bl-reason');
  if (!ipInput) return;
  const ip = ipInput.value.trim();
  const ok = /^(\d{1,3}\.){3}\d{1,3}$/.test(ip) && ip.split('.').every(n => Number(n) <= 255);
  if (!ok) {
    showNotification({ title: 'IP 格式不正确', body: '请输入合法的 IPv4 地址。', app: 'finder' });
    return;
  }
  if (state.blacklist.some(b => b.ip === ip)) {
    showNotification({ title: '已在黑名单', body: ip + ' 已存在。', app: 'finder' });
    return;
  }
  state.blacklist.unshift({ ip, reason: (reasonInput.value || '').trim() || '未填写原因', time: '刚刚' });
  renderSettings();
  showNotification({ title: '已加入黑名单', body: ip + ' 将无法访问系统。', app: 'finder' });
};

app.removeBlacklist = function (ip) {
  state.blacklist = state.blacklist.filter(b => b.ip !== ip);
  renderSettings();
  showNotification({ title: '已移出黑名单', body: ip + ' 已恢复访问。', app: 'finder' });
};

app.savePassword = function () {
  const cur = $('#pw-current');
  const nw = $('#pw-new');
  const cf = $('#pw-confirm');
  if (!cur || !nw || !cf) return;
  if (cur.value !== state.adminPassword) {
    showNotification({ title: '当前密码错误', body: '请检查后重试。', app: 'finder' });
    return;
  }
  if (nw.value.length < 8 || nw.value.length > 64) {
    showNotification({ title: '新密码不符合要求', body: '长度需为 8–64 位。', app: 'finder' });
    return;
  }
  if (!/[A-Za-z]/.test(nw.value) || !/[0-9]/.test(nw.value)) {
    showNotification({ title: '新密码不符合要求', body: '至少包含字母和数字。', app: 'finder' });
    return;
  }
  if (nw.value !== cf.value) {
    showNotification({ title: '两次输入不一致', body: '请重新确认新密码。', app: 'finder' });
    return;
  }
  state.adminPassword = nw.value;
  cur.value = '';
  nw.value = '';
  cf.value = '';
  showNotification({ title: '密码已更新', body: '其他已登录会话已失效。', app: 'finder' });
};

/* ══════════════════════════════════════════════════════════════
   Menu bar / Control Center / Notifications
   ══════════════════════════════════════════════════════════════ */
const MENUS = {
  app: [
    { label: '上传文件…', action: 'upload', shortcut: '⌘U' },
    { label: '快速预览', action: 'quicklook', shortcut: 'Space' },
    { label: '管理所有文件', action: 'manageFiles', adminOnly: true },
    { sep: true },
    { label: '管理工作台…', action: 'settings', shortcut: '⌘,', adminOnly: true },
    { label: '切换深色模式', action: 'theme', checked: () => state.theme === 'dark' },
    { label: '锁定屏幕', action: 'lock', shortcut: '⌃⌘Q', dynamicLabel: true },
    { sep: true },
    { label: '关于 ShareDuck', action: 'about' },
    { label: '退出登录', action: 'logout', shortcut: '⌘Q' }
  ],
  file: [
    { label: '上传文件…', action: 'upload', shortcut: '⌘U' },
    { label: '快速预览', action: 'quicklook', shortcut: 'Space' },
    { label: '管理所有文件', action: 'manageFiles', adminOnly: true },
    { sep: true },
    { label: '新建共享文件夹', action: 'newfolder', shortcut: '⇧⌘N' },
    { label: '关闭窗口', action: 'close', shortcut: '⌘W' }
  ],
  view: [
    { label: '图标视图', action: 'grid', shortcut: '⌘1', checked: () => state.finder.view === 'grid' },
    { label: '列表视图', action: 'list', shortcut: '⌘2', checked: () => state.finder.view === 'list' },
    { sep: true },
    { label: '切换深色模式', action: 'theme', shortcut: '⌃⌘D', checked: () => state.theme === 'dark' }
  ],
  window: [
    { label: '最小化', action: 'minimize', shortcut: '⌘M' },
    { label: '缩放', action: 'maximize' },
    { sep: true },
    { label: '前置全部窗口', action: 'front' }
  ],
  help: [
    { label: 'ShareDuck 帮助', action: 'help' },
    { label: '设计说明', action: 'design' }
  ]
};

function closeMenus() {
  const dd = $('#menu-dropdown');
  if (dd) {
    dd.classList.add('hidden');
    dd.innerHTML = '';
  }
  $$('[data-menu]').forEach(btn => btn.classList.remove('open'));
}

function openMenu(name, btn) {
  const dd = $('#menu-dropdown');
  if (!dd) return;
  const wasOpen = btn.classList.contains('open');
  closeMenus();
  if (wasOpen) return;

  const items = (MENUS[name] || []).filter(item => !item.adminOnly || state.role === 'admin');
  dd.innerHTML = items.map(item => {
    if (item.sep) return '<div class="menu-sep"></div>';
    const checked = item.checked ? item.checked() : false;
    const label = item.dynamicLabel && item.action === 'lock'
      ? (state.role === 'admin' ? '锁定屏幕' : '管理员登录…')
      : item.label;
    return '<button class="menu-item" data-action="' + item.action + '">' +
      '<span class="mi-left"><span class="mi-check" style="width:13px;height:13px;display:grid;place-items:center">' +
        (checked ? icon('check', 12) : '') + '</span>' +
        (item.icon ? icon(item.icon, 14) : '') + '<span>' + label + '</span></span>' +
      (item.shortcut ? '<span class="menu-shortcut">' + item.shortcut + '</span>' : '') +
    '</button>';
  }).join('');
  dd.classList.remove('hidden');

  const rect = btn.getBoundingClientRect();
  const width = dd.offsetWidth || 228;
  dd.style.left = Math.min(rect.left, window.innerWidth - width - 8) + 'px';
  dd.style.top = Math.max(rect.bottom + 6, 54) + 'px';
  btn.classList.add('open');
}

function handleMenuAction(action) {
  closeMenus();
  switch (action) {
    case 'about':
    case 'design':
    case 'help':
      openWindow('about');
      break;
    case 'settings':
      if (state.role === 'admin') openWindow('settings');
      else showLogin();
      break;
    case 'lock':
      showLogin();
      break;
    case 'logout':
      showLogin();
      break;
    case 'manageFiles':
      state.finder.category = 'all';
      state.finder.query = '';
      state.finder.selected = null;
      openWindow('finder');
      renderFinder();
      showNotification({ title: '管理员视图', body: '当前展示全部公开与私享文件。', app: 'finder' });
      break;
    case 'upload':
      openWindow('finder');
      setTimeout(openUploadSheet, 260);
      break;
    case 'quicklook':
      if (state.finder.selected != null) openQuickLook(state.finder.selected);
      else showNotification({ title: '未选择文件', body: '先在文件共享里选择一个文件。', app: 'finder' });
      break;
    case 'grid':
    case 'list':
      state.finder.view = action;
      openWindow('finder');
      renderFinder();
      break;
    case 'theme':
      toggleTheme();
      break;
    case 'close':
      if (state.activeApp) closeWindow(state.activeApp);
      break;
    case 'minimize':
      if (state.activeApp) minimizeWindow(state.activeApp);
      break;
    case 'maximize':
      if (state.activeApp) toggleMaximize(state.activeApp);
      break;
    case 'front':
      openWindow('finder');
      break;
    case 'newfolder':
      showNotification({ title: '共享文件夹', body: '演示环境：已创建“新建文件夹”。', app: 'finder' });
      break;
  }
}

function bindMenus() {
  $$('[data-menu]').forEach(btn => {
    btn.addEventListener('click', (e) => {
      e.stopPropagation();
      closeControlCenter();
      openMenu(btn.dataset.menu, btn);
    });
  });

  const dd = $('#menu-dropdown');
  if (dd) {
    dd.addEventListener('click', (e) => {
      const item = e.target.closest('[data-action]');
      if (!item) return;
      handleMenuAction(item.dataset.action);
    });
  }

  document.addEventListener('click', (e) => {
    if (!e.target.closest('[data-menu]') && !e.target.closest('#menu-dropdown')) closeMenus();
    if (!e.target.closest('#cc-btn') && !e.target.closest('#control-center') && !e.target.closest('[data-cc]')) closeControlCenter();
  });
}

function toggleTheme() {
  document.body.classList.toggle('dark');
  state.theme = document.body.classList.contains('dark') ? 'dark' : 'light';
  const sw = $('#cc-theme-switch');
  if (sw) sw.classList.toggle('on', state.theme === 'dark');
}

function closeControlCenter() {
  const cc = $('#control-center');
  if (cc) cc.classList.add('hidden');
}

function openControlCenter() {
  closeMenus();
  clearNotifications();
  const cc = $('#control-center');
  if (!cc) return;
  cc.classList.toggle('hidden');
}

function clearNotifications() {
  $$('#notification-root .notification').forEach(el => el.remove());
}

function bindControlCenter() {
  const btn = $('#cc-btn');
  if (btn) btn.addEventListener('click', (e) => { e.stopPropagation(); openControlCenter(); });
  $$('[data-cc]').forEach(el => {
    el.addEventListener('click', (e) => { e.stopPropagation(); openControlCenter(); });
  });

  const cc = $('#control-center');
  if (!cc) return;
  cc.addEventListener('click', (e) => {
    const action = e.target.closest('[data-cc-action]');
    if (action) {
      closeControlCenter();
      const target = action.dataset.ccAction;
      if (target === 'activity' && state.role === 'admin') openWindow('activity');
      if (target === 'settings' && state.role === 'admin') openWindow('settings');
      return;
    }
    const sw = e.target.closest('[data-toggle]');
    if (!sw) return;
    const kind = sw.dataset.toggle;
    if (kind === 'theme') {
      toggleTheme();
      return;
    }
    if (kind === 'notify') {
      state.notifications = !state.notifications;
      sw.classList.toggle('on', state.notifications);
    }
  });
}

/* ── Notifications ────────────────────────────────────────── */
const APP_META = {
  messages: { name: '私享消息', icon: 'chat' },
  finder: { name: '文件共享', icon: 'folder' },
  activity: { name: '运行状态', icon: 'pulse' },
  settings: { name: '管理工作台', icon: 'gear' }
};

function showNotification(opts) {
  if (!state.notifications) return;
  closeControlCenter();
  const root = $('#notification-root');
  if (!root) return;
  const meta = APP_META[opts.app] || APP_META.finder;
  const el = document.createElement('div');
  el.className = 'notification';
  el.innerHTML =
    '<span class="n-icon ' + (opts.app || 'finder') + '">' + icon(meta.icon, 18) + '</span>' +
    '<div class="n-main"><div class="n-top"><span class="n-app">' + meta.name + '</span>' +
      '<span class="n-time">' + (opts.time || '现在') + '</span></div>' +
      '<div class="n-title">' + esc(opts.title || '') + '</div>' +
      '<div class="n-body">' + esc(opts.body || '') + '</div></div>';
  root.appendChild(el);
  const dismiss = () => {
    el.classList.add('out');
    setTimeout(() => el.remove(), 220);
  };
  el.addEventListener('click', () => {
    dismiss();
    if (typeof opts.onClick === 'function') opts.onClick();
  });
  setTimeout(dismiss, 6000);
}

/* ══════════════════════════════════════════════════════════════
   Login / role
   ══════════════════════════════════════════════════════════════ */
function showLogin() {
  closeMenus();
  closeControlCenter();
  closeUserMenu();
  hideContextMenu();
  const screen = $('#login-screen');
  if (!screen) return;
  document.body.classList.add('login-active');
  screen.classList.remove('hidden', 'leaving');
  state.loginAttempts = 0;
  state.loginLockUntil = 0;
  if (state.loginLockTimer) {
    clearTimeout(state.loginLockTimer);
    state.loginLockTimer = null;
  }
  const input = $('#login-password');
  if (input) {
    input.disabled = false;
    input.value = '';
  }
  $$('.login-submit').forEach(btn => { btn.disabled = false; });
  const err = $('#login-error');
  if (err) {
    err.textContent = '';
    err.classList.remove('locked');
  }
  setTimeout(() => {
    if (input && !input.disabled) input.focus();
  }, 120);
}

function enterDesktop(role, options = {}) {
  const silent = options.silent === true;
  state.role = role;
  state.loginAttempts = 0;
  state.loginLockUntil = 0;
  if (state.loginLockTimer) {
    clearTimeout(state.loginLockTimer);
    state.loginLockTimer = null;
  }
  applyRole();
  const screen = $('#login-screen');
  if (screen) {
    document.body.classList.remove('login-active');
    if (silent) {
      screen.classList.add('hidden');
      screen.classList.remove('leaving');
    } else {
      screen.classList.add('leaving');
      setTimeout(() => {
        screen.classList.add('hidden');
        screen.classList.remove('leaving');
      }, 380);
    }
  }
  openWindow('finder');
  if (!silent) {
    showNotification({
      title: role === 'admin' ? '欢迎回来，超级管理员' : '欢迎，' + CURRENT_USER,
      body: role === 'admin' ? '已进入管理员视图，可管理全部文件与访问策略。' : '普通用户免登录 · 10.1.131.42',
      app: role === 'admin' ? 'settings' : 'finder'
    });
  }
}

function applyRole() {
  const guest = state.role === 'guest';
  document.body.classList.toggle('role-guest', guest);
  const avatar = $('#user-avatar');
  const name = $('#user-name');
  if (avatar) avatar.textContent = guest ? '蒲' : '管';
  if (name) name.textContent = guest ? CURRENT_USER : '超级管理员';
  if (guest) {
    closeWindow('activity');
    closeWindow('settings');
    const ql = state.quicklookId != null ? fileById(state.quicklookId) : null;
    if (state.quicklookId != null && (!ql || !canAccessFile(ql))) closeWindow('quicklook');
  }
  renderFinder();
}

app.login = function (e) {
  e.preventDefault();
  if (Date.now() < state.loginLockUntil) return;
  const input = $('#login-password');
  const err = $('#login-error');
  if (!input) return;
  const val = input.value;
  if (!val) {
    if (err) err.textContent = '请输入管理员密码';
    input.focus();
    return;
  }
  if (val === state.adminPassword) {
    if (err) {
      err.textContent = '';
      err.classList.remove('locked');
    }
    enterDesktop('admin');
    return;
  }

  state.loginAttempts++;
  input.value = '';
  const screen = $('#login-screen');
  if (screen) {
    screen.classList.remove('shake');
    void screen.offsetWidth;
    screen.classList.add('shake');
    setTimeout(() => screen.classList.remove('shake'), 350);
  }
  if (state.loginAttempts >= 5) {
    state.loginLockUntil = Date.now() + 15000;
    startLoginLock();
  } else if (err) {
    err.textContent = '密码错误，请重试（还可尝试 ' + (5 - state.loginAttempts) + ' 次）';
  }
};

function startLoginLock() {
  const input = $('#login-password');
  const btn = $('.login-submit');
  const err = $('#login-error');
  if (input) input.disabled = true;
  if (btn) btn.disabled = true;
  const tick = () => {
    const left = Math.ceil((state.loginLockUntil - Date.now()) / 1000);
    if (left <= 0) {
      state.loginLockUntil = 0;
      state.loginAttempts = 0;
      if (input) input.disabled = false;
      if (btn) btn.disabled = false;
      if (err) {
        err.textContent = '';
        err.classList.remove('locked');
      }
      state.loginLockTimer = null;
      if (input) input.focus();
      return;
    }
    if (err) {
      err.textContent = '尝试次数过多，请 ' + left + ' 秒后再试（演示环境；正式环境 15 分钟）';
      err.classList.add('locked');
    }
    state.loginLockTimer = setTimeout(tick, 250);
  };
  tick();
}

function enterGuest() {
  enterDesktop('guest');
}

function closeUserMenu() {
  const menu = $('#user-menu');
  if (menu) {
    menu.classList.add('hidden');
    menu.innerHTML = '';
  }
}

function openUserMenu() {
  const menu = $('#user-menu');
  if (!menu) return;
  if (!menu.classList.contains('hidden')) {
    closeUserMenu();
    return;
  }
  closeMenus();
  closeControlCenter();
  const admin = state.role === 'admin';
  menu.innerHTML =
    '<div class="user-menu-head"><span class="user-menu-avatar">' + (admin ? '管' : '蒲') + '</span>' +
      '<div><div class="user-menu-name">' + (admin ? '超级管理员' : CURRENT_USER) + '</div>' +
      '<div class="user-menu-role">' + (admin ? '管理员 · 全部文件与策略' : '普通用户 · 10.1.131.42') + '</div></div></div>' +
    '<button class="user-menu-item" data-user-action="lock">' + icon('lock', 13) + (admin ? '锁定屏幕' : '管理员登录…') + '</button>' +
    (admin ? '<button class="user-menu-item" data-user-action="switch">' + icon('user', 13) + '切换为普通用户（演示）</button>' : '') +
    '<div class="user-menu-sep"></div>' +
    '<button class="user-menu-item" data-user-action="about">' + icon('info', 13) + '关于 ShareDuck</button>';
  menu.classList.remove('hidden');
}

app.userAction = function (action) {
  closeUserMenu();
  if (action === 'lock') showLogin();
  if (action === 'switch') {
    state.role = 'guest';
    applyRole();
    openWindow('finder');
    showNotification({ title: '已切换为普通用户', body: '管理员应用已从 Dock 隐藏。', app: 'finder' });
  }
  if (action === 'about') openWindow('about');
};

function bindLogin() {
  const form = $('#login-form');
  if (form) form.addEventListener('submit', app.login);
  const guest = $('#login-guest');
  if (guest) guest.addEventListener('click', enterGuest);
  const userBtn = $('#user-btn');
  if (userBtn) {
    userBtn.addEventListener('click', (e) => {
      e.stopPropagation();
      openUserMenu();
    });
  }
  const userMenu = $('#user-menu');
  if (userMenu) {
    userMenu.addEventListener('click', (e) => {
      const item = e.target.closest('[data-user-action]');
      if (item) app.userAction(item.dataset.userAction);
    });
  }
  document.addEventListener('click', (e) => {
    if (!e.target.closest('#user-btn') && !e.target.closest('#user-menu')) closeUserMenu();
  });
}

/* ══════════════════════════════════════════════════════════════
   Clock / global keys / init
   ══════════════════════════════════════════════════════════════ */
function updateClock() {
  const el = $('#clock');
  if (!el) return;
  const d = new Date();
  const week = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];
  el.textContent = (d.getMonth() + 1) + '月' + d.getDate() + '日 ' + week[d.getDay()] + ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
}

function isTyping() {
  const el = document.activeElement;
  return el && (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || el.isContentEditable);
}

function bindGlobalKeys() {
  document.addEventListener('keydown', (e) => {
    if (document.body.classList.contains('login-active')) return;
    if (e.key === 'Escape') {
      if (!$('#context-menu').classList.contains('hidden')) {
        hideContextMenu();
        return;
      }
      if (!$('#user-menu').classList.contains('hidden')) {
        closeUserMenu();
        return;
      }
      if (!$('#menu-dropdown').classList.contains('hidden')) {
        closeMenus();
        return;
      }
      if (!$('#control-center').classList.contains('hidden')) {
        closeControlCenter();
        return;
      }
      if (!$('#upload-sheet').classList.contains('hidden')) {
        closeUploadSheet();
        return;
      }
      if (isVisible('quicklook')) {
        closeWindow('quicklook');
        return;
      }
      if (isVisible('about')) {
        closeWindow('about');
        return;
      }
    }

    if (e.code === 'Space' && !isTyping()) {
      if (isVisible('quicklook')) {
        e.preventDefault();
        closeWindow('quicklook');
        return;
      }
      if (state.activeApp === 'finder' && state.finder.selected != null) {
        e.preventDefault();
        openQuickLook(state.finder.selected);
        return;
      }
    }

    if (!(e.metaKey || e.ctrlKey) || isTyping()) return;
    if (e.key.toLowerCase() === 'k') {
      e.preventDefault();
      const search = $('#global-search');
      if (search) {
        search.focus();
        search.select();
      }
      return;
    }
    if (e.key === '1') {
      e.preventDefault();
      state.finder.view = 'grid';
      openWindow('finder');
      renderFinder();
    }
    if (e.key === '2') {
      e.preventDefault();
      state.finder.view = 'list';
      openWindow('finder');
      renderFinder();
    }
    if (e.key.toLowerCase() === 'u') {
      e.preventDefault();
      openWindow('finder');
      setTimeout(openUploadSheet, 220);
    }
    if (e.key === ',') {
      e.preventDefault();
      if (state.role === 'admin') openWindow('settings');
      else showLogin();
    }
    if (e.key.toLowerCase() === 'w' && state.activeApp) {
      e.preventDefault();
      closeWindow(state.activeApp);
    }
    if (e.key.toLowerCase() === 'm' && state.activeApp) {
      e.preventDefault();
      minimizeWindow(state.activeApp);
    }
  });
}

function bindCommandBar() {
  const upload = $('#cmd-upload');
  if (upload) {
    upload.addEventListener('click', (e) => {
      e.stopPropagation();
      closeMenus();
      closeControlCenter();
      openWindow('finder');
      setTimeout(openUploadSheet, 180);
    });
  }

  const search = $('#global-search');
  if (!search) return;
  const applyQuery = (value) => {
    state.finder.category = 'all';
    state.finder.query = value;
    state.finder.selected = null;
    openWindow('finder');
    const finderSearch = $('#finder-search');
    if (finderSearch && finderSearch.value !== value) finderSearch.value = value;
  };
  search.addEventListener('input', () => applyQuery(search.value));
  search.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      search.value = '';
      applyQuery('');
      search.blur();
    }
    if (e.key === 'Enter') {
      e.preventDefault();
      applyQuery(search.value);
    }
  });
}

function init() {
  initData();
  updateClock();
  setInterval(updateClock, 10000);

  bindWindowChrome();
  bindFinder();
  bindMessages();
  bindActivity();
  bindSettings();
  bindMenus();
  bindControlCenter();
  bindGlobalKeys();
  bindCommandBar();
  bindLogin();

  renderFinder();
  renderMessages();
  renderActivity();
  renderSettings();
  updateDock();
  focusWindow('finder');
  enterDesktop('guest', { silent: true });

  setInterval(tickActivity, 3000);
}

window.app = app;
init();