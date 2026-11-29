/**
 * PriceLens 存储层封装
 * --------------------
 * 目录结构（规范 §8.1）：
 *   %APPDATA%/pricelens/
 *   ├── cache/…          （由 CacheManager 管理）
 *   ├── settings.json    （主题 / 盯价配置）
 *   └── logs/crawl.log
 *
 * 敏感字段（linkstars_apikey / mmb_cookie / mobileSyncToken）落盘前用 Electron
 * safeStorage 加密（Windows 下即 DPAPI），settings.json 里形如 "enc:v1:<base64>"；
 * getSettings()/updateSettings() 对外仍是内存明文，调用方无需感知加解密。
 *
 * 红线 #14：主进程禁止同步 fs —— 全部 fs.promises 异步 IO；
 * JSON 写入采用 tmp + rename 原子写，避免断电产生半截文件。
 */
'use strict';

const fs = require('node:fs/promises');
const path = require('node:path');
const crypto = require('node:crypto');

/** 需要加密落盘的敏感字段；settings.json 中不得出现它们的明文 */
const SECRET_FIELDS = Object.freeze(['linkstars_apikey', 'mmb_cookie', 'mobileSyncToken']);
/** 密文格式：enc:v1:<base64(safeStorage.encryptString(...))> */
const ENC_PREFIX = 'enc:v1:';

/** 应用默认设置 */
const DEFAULT_SETTINGS = {
  theme: 'system',        // 'light' | 'dark' | 'system'
  watches: [],            // 多商品盯价：{ id, keyword, url, target, current, lowest, paused, notified, alerted, since, lastChecked, lastError }
  watch: null,            // v2.2 及以前单条盯价；initStorage 迁移进 watches 后置空
  linkstars_apikey: '',   // 星罗好货开放平台 apikey（历史低价参考）
  mmb_cookie: '',         // 慢慢买登录 Cookie（完整历史曲线）
  mobileSyncEnabled: false, // 手机 App 局域网联动（WebDAV）开关
  mobileSyncToken: '',      // 手机联动 Basic Auth 口令（本机随机生成）
};

/* ── 敏感字段加密（safeStorage / 迁移） ─────────────── */

/**
 * 惰性取 electron 主进程模块。
 * 单元测试用 node 直接 require 本文件时 electron 不可用，因此不能在模块顶层解构；
 * 纯函数（加解密、迁移判定）也不依赖 electron。
 * @returns {any|null}
 */
function electronModule() {
  try {
    return require('electron');
  } catch {
    return null;
  }
}

/** 取 userData 目录；没有 electron app（纯 node 环境）时抛可读错误 */
function userDataDir() {
  const electron = electronModule();
  const app = electron && electron.app;
  if (!app || typeof app.getPath !== 'function') throw new Error('electron app 不可用');
  return app.getPath('userData');
}

let safeStorageWarned = false;

/** 系统加密不可用时只警告一次（不输出任何字段内容） */
function warnSafeStorageUnavailableOnce() {
  if (safeStorageWarned) return;
  safeStorageWarned = true;
  console.warn('[storage] 系统加密不可用（safeStorage），敏感设置将以明文保存；请检查系统钥匙串 / DPAPI 服务');
}

/**
 * 取可用的 safeStorage。不可用（Linux 无钥匙串 / 纯 node 测试）返回 null 且只警告一次。
 * @returns {null | {encryptString: (s: string) => Buffer, decryptString: (b: Buffer) => string}}
 */
function getSafeStorage() {
  const electron = electronModule();
  const safeStorage = electron && electron.safeStorage;
  if (!safeStorage
      || typeof safeStorage.isEncryptionAvailable !== 'function'
      || typeof safeStorage.encryptString !== 'function'
      || typeof safeStorage.decryptString !== 'function') {
    warnSafeStorageUnavailableOnce();
    return null;
  }
  try {
    if (safeStorage.isEncryptionAvailable()) return safeStorage;
  } catch { /* 视为不可用，走明文回退 */ }
  warnSafeStorageUnavailableOnce();
  return null;
}

/** 值是否已是本模块写出的密文格式 */
function isEncryptedSecret(value) {
  return typeof value === 'string' && value.startsWith(ENC_PREFIX);
}

/**
 * 是否存在待迁移的明文敏感字段（空字段 / 已加密字段不算）。
 * @param {any} source settings 风格对象
 * @returns {boolean}
 */
function needsSecretMigration(source) {
  if (!source || typeof source !== 'object') return false;
  return SECRET_FIELDS.some((key) => {
    const value = source[key];
    return typeof value === 'string' && value.length > 0 && !isEncryptedSecret(value);
  });
}

/**
 * 纯函数：把敏感字段加密成 "enc:v1:<payload>"，其它字段原样返回（不修改入参）。
 * encode(plain) 返回 base64 密文；返回空 / 非字符串视为「加密不可用」，该字段保持明文。
 * @param {any} source
 * @param {(plain: string) => string|null|undefined} encode
 * @returns {any}
 */
function protectSecrets(source, encode) {
  const out = { ...(source || {}) };
  if (typeof encode !== 'function') return out;
  for (const key of SECRET_FIELDS) {
    const value = out[key];
    if (typeof value !== 'string' || value.length === 0) continue;
    if (isEncryptedSecret(value)) continue; // 幂等：不二次包裹
    const payload = encode(value);
    if (typeof payload === 'string' && payload.length > 0) out[key] = `${ENC_PREFIX}${payload}`;
  }
  return out;
}

/**
 * 纯函数：把磁盘上的敏感字段解密回内存明文（不修改入参）。
 * 明文保持原样（迁移由 initStorage 负责）；密文解密失败 → 该字段清空并警告，
 * 绝不把密文当作明文继续使用。
 * @param {any} source
 * @param {(payload: string) => string} decode
 * @returns {any}
 */
function revealSecrets(source, decode) {
  const out = { ...(source || {}) };
  for (const key of SECRET_FIELDS) {
    const value = out[key];
    if (typeof value !== 'string' || !isEncryptedSecret(value)) continue;
    let plain = null;
    try {
      plain = decode(value.slice(ENC_PREFIX.length));
    } catch {
      plain = null;
    }
    if (typeof plain === 'string') {
      out[key] = plain;
    } else {
      out[key] = '';
      console.warn(`[storage] 敏感字段 ${key} 解密失败，已清空（请重新填写或重新开启手机联动）`);
    }
  }
  return out;
}

/** safeStorage 加密 → base64；不可用 / 失败返回 null（调用方回退明文） */
function encodeWithSafeStorage(plain) {
  const safeStorage = getSafeStorage();
  if (!safeStorage) return null;
  try {
    return safeStorage.encryptString(String(plain)).toString('base64');
  } catch {
    console.warn('[storage] 敏感字段加密失败，本次以明文保存（不输出字段内容）');
    return null;
  }
}

/** "enc:v1:<base64>" → 明文；没有 safeStorage 时抛错（由 revealSecrets 清空该字段） */
function decodeWithSafeStorage(payload) {
  const safeStorage = getSafeStorage();
  if (!safeStorage) throw new Error('safeStorage 不可用');
  return safeStorage.decryptString(Buffer.from(payload, 'base64'));
}


/** 生成盯价目标 ID（无需引入 uuid 依赖） */
function newWatchId() {
  return `w_${Date.now().toString(36)}_${crypto.randomBytes(3).toString('hex')}`;
}

/**
 * 规整盯价列表：兼容 v2.2 的单条 watch；丢掉无链接/无目标价的脏数据。
 * @param {any} rawWatches
 * @param {any} [legacyWatch]
 * @returns {Array<object>}
 */
function normalizeWatches(rawWatches, legacyWatch) {
  const source = Array.isArray(rawWatches) ? rawWatches.slice() : [];
  if (source.length === 0 && legacyWatch && typeof legacyWatch === 'object') source.push(legacyWatch);

  const out = [];
  const seenUrls = new Set();
  for (const raw of source) {
    if (!raw || typeof raw !== 'object') continue;
    const url = String(raw.url || '').trim();
    const target = Number(raw.target);
    if (!/^https?:\/\//i.test(url) || !(target > 0)) continue;
    if (seenUrls.has(url)) continue; // 同一商品只保留一条
    seenUrls.add(url);
    const current = Number(raw.current);
    const lowest = Number(raw.lowest);
    const lastAlertPrice = Number(raw.lastAlertPrice);
    out.push({
      id: String(raw.id || '').trim() || newWatchId(),
      keyword: String(raw.keyword || '').slice(0, 100),
      url,
      target,
      current: Number.isFinite(current) && current > 0 ? current : null,
      lowest: Number.isFinite(lowest) && lowest > 0 ? lowest : null,
      paused: Boolean(raw.paused),
      notified: Boolean(raw.notified),
      alerted: Boolean(raw.alerted),
      since: Number(raw.since) || Date.now(),
      lastChecked: Number(raw.lastChecked) || 0,
      lastError: raw.lastError ? String(raw.lastError).slice(0, 200) : null,
      lastAlertAt: Number(raw.lastAlertAt) || 0,
      lastAlertPrice: Number.isFinite(lastAlertPrice) && lastAlertPrice > 0 ? lastAlertPrice : null,
      alertCount: Math.max(0, Math.round(Number(raw.alertCount) || 0)),
    });
  }
  return out;
}

let settings = { ...DEFAULT_SETTINGS };

let persistChain = Promise.resolve();

/**
 * 把内存设置（敏感字段加密后）原子写入 settings.json。
 * 所有 settings 落盘都走这里 → 磁盘上永远不会出现三个敏感字段的明文。
 * 写入串行化：连续 updateSettings（如轮换 token 后紧接写开关）不会并发写同一个 .tmp。
 * @returns {Promise<void>}
 */
function persistSettings() {
  // 调用瞬间做同步快照：排队期间 settings 可能继续变化，每次写的是当时的完整状态
  const snapshot = protectSecrets(settings, encodeWithSafeStorage);
  const task = async () => {
    await writeJson(path.join(userDataDir(), 'settings.json'), snapshot);
  };
  persistChain = persistChain.then(task).catch(() => {});
  return persistChain;
}

/**
 * 初始化：确保目录存在、异步加载 settings.json。
 * 在 app.whenReady 后 await 调用一次。
 *
 * 加载流程：解析 → 敏感字段解密到内存 →（旧明文）加密回写 → 迁移 v2.2 单条 watch。
 */
async function initStorage() {
  const dir = userDataDir(); // %APPDATA%/pricelens
  await fs.mkdir(path.join(dir, 'cache'), { recursive: true });
  await fs.mkdir(path.join(dir, 'logs'), { recursive: true });
  let migrated = false;        // v2.2 单条 watch → v2.3 watches[]
  let secretMigrated = false;  // 敏感字段明文 → 密文
  try {
    const raw = await fs.readFile(path.join(dir, 'settings.json'), 'utf-8');
    const parsed = JSON.parse(raw);
    if (parsed && typeof parsed === 'object') {
      const loaded = { ...DEFAULT_SETTINGS, ...parsed };
      secretMigrated = needsSecretMigration(loaded);
      // 已是 enc:v1: 的解密到内存；坏密文清空 + 警告，绝不当明文用
      settings = revealSecrets(loaded, decodeWithSafeStorage);
      migrated = Boolean(parsed.watch);
    }
  } catch {
    settings = { ...DEFAULT_SETTINGS }; // 不存在或损坏 → 默认值
  }
  // 敏感字段必须是字符串，脏数据统一清空（避免后续加密分支处理 null/对象）
  for (const key of SECRET_FIELDS) {
    if (typeof settings[key] !== 'string') settings[key] = '';
  }
  // v2.2 单条 watch → v2.3 watches[]；迁移后把旧字段置空
  settings.watches = normalizeWatches(settings.watches, settings.watch);
  settings.watch = null;
  // 旧明文凭证第一次启动时立即加密重写（迁移），之后不再重复迁移
  if (migrated || secretMigrated) {
    await persistSettings().catch(() => {});
  }
}

/**
 * 读取当前设置（内存明文，只读引用，勿直接修改内部字段）。
 * @returns {typeof DEFAULT_SETTINGS}
 */
function getSettings() {
  return settings;
}

/**
 * 合并明文设置并异步持久化；落盘时敏感字段自动加密（调用方无需传密文）。
 * @param {Partial<typeof DEFAULT_SETTINGS>} patch
 */
function updateSettings(patch) {
  settings = { ...settings, ...patch };
  // 复用 writeJson 的 tmp + rename 原子写：
  // 直接 writeFile 会违反本模块自身的原子写约定（并发写可互覆盖、断电产生半截文件）
  persistSettings().catch(() => {});
  return settings;
}

/* ── 通用文件工具（CacheManager 复用） ─────────────── */

/**
 * 确保目录存在。
 * @param {string} dir
 */
async function ensureDir(dir) {
  await fs.mkdir(dir, { recursive: true });
}

/**
 * 读取 JSON 文件，失败返回 fallback。
 * @param {string} file
 * @param {any} [fallback=null]
 */
async function readJson(file, fallback = null) {
  try {
    return JSON.parse(await fs.readFile(file, 'utf-8'));
  } catch {
    return fallback;
  }
}

/**
 * 原子写 JSON：先写 .tmp 再 rename。
 * @param {string} file
 * @param {any} data
 */
async function writeJson(file, data) {
  const tmp = `${file}.${process.pid}.tmp`;
  await fs.writeFile(tmp, JSON.stringify(data), 'utf-8');
  await fs.rename(tmp, file);
}

/** 递归统计目录字节数（不存在返回 0） */
async function dirSizeBytes(dir) {
  let total = 0;
  let entries;
  try {
    entries = await fs.readdir(dir, { withFileTypes: true });
  } catch {
    return 0;
  }
  for (const entry of entries) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      total += await dirSizeBytes(full);
    } else {
      try {
        total += (await fs.stat(full)).size;
      } catch { /* 文件可能已被并发删除 */ }
    }
  }
  return total;
}

/** 递归删除目录（不存在则忽略） */
async function removeDir(dir) {
  await fs.rm(dir, { recursive: true, force: true });
}

/* ── 内部测试钩子（仅 _unit_check.js 使用，纯函数、不依赖 electron） ── */

/**
 * 测试用：加密敏感字段，encode 由调用方注入（避免依赖真实 safeStorage）。
 * @param {any} source
 * @param {(plain: string) => string} encode
 * @returns {any}
 */
function _testProtectSecrets(source, encode) {
  return protectSecrets(source, encode);
}

/**
 * 测试用：解密敏感字段，decode 由调用方注入。
 * @param {any} source
 * @param {(payload: string) => string} decode
 * @returns {any}
 */
function _testRevealSecrets(source, decode) {
  return revealSecrets(source, decode);
}

/** 测试用：是否存在需要迁移的明文敏感字段 */
function _testNeedsSecretMigration(source) {
  return needsSecretMigration(source);
}

module.exports = {
  DEFAULT_SETTINGS,
  initStorage,
  normalizeWatches,
  newWatchId,
  getSettings,
  updateSettings,
  ensureDir,
  readJson,
  writeJson,
  dirSizeBytes,
  removeDir,
  _testProtectSecrets,
  _testRevealSecrets,
  _testNeedsSecretMigration,
};
