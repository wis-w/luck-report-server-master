/*
 * Luck-Report 自建登录鉴权引导脚本。
 * 作者：wyg
 * 创建时间：2026-11-27
 * 由 index.html / designer.html 在 UMD mount 之前调用：
 *   LuckReportAuthGuard.bootstrap({ baseURL, servletPrefix }).then(function (user) {
 *     if (!user) return;
 *     LuckReport.mount(...)
 *   })
 * 职责：
 *   1. 校验 sessionStorage 中的 token（调用 /system/auth/me），失效则跳转登录页；
 *   2. 根据数据库菜单执行路由守卫，无权限时跳转到首个可访问菜单；
 *   3. 根据数据库菜单元数据渲染左侧菜单；
 *   4. 在工作台工具栏注入当前用户资料、密码与退出登录入口。
 * 注意：安全边界在后端拦截器，本脚本只负责体验层。
 */
;(function (global) {
  'use strict'

  var TOKEN_KEY = 'luck-report-token'
  var HEADER_NAME = 'X-Access-Token'

  var currentUser = null
  var currentCtx = null
  var menuObserver = null
  var menuTimer = null
  var sidebarSignature = ''
  var expandedGroups = {}
  var activeSystemTab = ''
  var systemConsoleHost = null
  var accountDialogMode = ''
  var accountEventsBound = false
  var accountToastTimer = null

  function bootstrap(options) {
    var ctx = normalizeContext(options || {})
    currentCtx = ctx

    var token = captureTokenFromUrl()
    if (!token) {
      token = safeGetToken()
    } else {
      safeSetToken(token)
    }
    if (!token) {
      redirectToLogin(ctx)
      return Promise.resolve(null)
    }

    return fetchCurrentUser(ctx, token)
      .then(function (result) {
        if (result.authFailed) {
          safeRemoveToken()
          redirectToLogin(ctx)
          return null
        }
        if (result.networkError) {
          // 认证接口不可用时保留 UMD 自带页面，避免本地调试被登录页锁死；后端仍会拦截未授权请求。
          console.warn('[LuckReportAuthGuard] /system/auth/me 不可用，跳过前端引导', result.networkError)
          return { isAdmin: true, menus: [], roles: [], degraded: true }
        }
        var user = result.user
        currentUser = user
        if (!applyRouteGuard(ctx, user)) {
          return null
        }
        startMenuEnhancement(ctx, user)
        return user
      })
  }

  function normalizeContext(options) {
    var baseURL = options.baseURL || ''
    if (!baseURL) {
      var prefix = global.__LUCK_REPORT_SERVLET_PREFIX__ || ''
      var path = location.pathname
      if (prefix) {
        var marker = '/' + prefix
        var prefixIndex = path.indexOf(marker)
        if (prefixIndex >= 0) {
          baseURL = path.substring(0, prefixIndex + marker.length)
        }
      }
      if (!baseURL) {
        var idx = path.indexOf('/manage')
        baseURL = idx > 0 ? path.substring(0, idx) : ''
      }
    }
    return {
      baseURL: baseURL.replace(/\/+$/, ''),
      servletPrefix: options.servletPrefix || prefix
    }
  }

  function captureTokenFromUrl() {
    try {
      var params = new URLSearchParams(location.search)
      return params.get('token') || ''
    } catch (e) {
      return ''
    }
  }

  function safeGetToken() {
    try {
      return sessionStorage.getItem(TOKEN_KEY) || ''
    } catch (e) {
      return ''
    }
  }

  function safeSetToken(token) {
    try {
      sessionStorage.setItem(TOKEN_KEY, token)
    } catch (e) {
      /* ignore */
    }
  }

  function safeRemoveToken() {
    try {
      sessionStorage.removeItem(TOKEN_KEY)
    } catch (e) {
      /* ignore */
    }
  }

  function fetchCurrentUser(ctx, token) {
    var headers = {}
    headers[HEADER_NAME] = token
    return fetch(ctx.baseURL + '/system/auth/me', {
      method: 'GET',
      headers: headers,
      credentials: 'same-origin',
      cache: 'no-store'
    })
      .then(function (response) {
        return response.json().catch(function () {
          return null
        })
      })
      .then(function (body) {
        if (!body || body.code !== 0 || !body.data) {
          return { authFailed: true }
        }
        return { user: body.data }
      })
      .catch(function (error) {
        return { networkError: error }
      })
  }

  function redirectToLogin(ctx) {
    if (location.pathname.indexOf('/login') >= 0) {
      return
    }
    var redirect = location.pathname + location.search
    location.replace(ctx.baseURL + '/login?redirect=' + encodeURIComponent(redirect))
  }

  function relativePath(ctx) {
    var path = location.pathname
    if (ctx.baseURL && path.indexOf(ctx.baseURL) === 0) {
      path = path.substring(ctx.baseURL.length)
    }
    path = path.replace(/\/+$/, '')
    return path || '/'
  }

  function menuItems(user) {
    return user && Array.isArray(user.menuItems) ? user.menuItems : []
  }

  function visibleMenuItems(user) {
    return menuItems(user).filter(function (item) {
      return item && item.visible !== false
    })
  }

  function internalPath(path) {
    var value = String(path || '').trim()
    if (!value || /^https?:\/\//i.test(value)) {
      return ''
    }
    return value.charAt(0) === '/' ? value : '/' + value
  }

  function pathMatches(relative, path) {
    var target = internalPath(path)
    if (!target) {
      return false
    }
    if (relative === target) {
      return true
    }
    return target !== '/' && relative.indexOf(target + '/') === 0
  }

  function findMenuByPath(items, relative) {
    for (var i = 0; i < items.length; i++) {
      if (pathMatches(relative, items[i].path)) {
        return items[i]
      }
    }
    return null
  }

  function firstAllowedPage(user) {
    var items = visibleMenuItems(user)
    for (var i = 0; i < items.length; i++) {
      var path = internalPath(items[i].path)
      if (path) {
        return path
      }
    }
    return ''
  }

  function applyRouteGuard(ctx, user) {
    var rel = relativePath(ctx)
    if (user.isAdmin || rel === '/welcome') {
      return true
    }
    var items = menuItems(user)
    if (!items.length) {
      showBlockedOverlay('当前账号尚未分配任何菜单权限，请联系系统管理员。')
      return false
    }
    if (findMenuByPath(items, rel)) {
      return true
    }
    var knownPaths = user.menuPaths || []
    var known = false
    for (var i = 0; i < knownPaths.length; i++) {
      if (pathMatches(rel, knownPaths[i])) {
        known = true
        break
      }
    }
    if (!known) {
      return true
    }
    var target = firstAllowedPage(user)
    if (!target) {
      showBlockedOverlay('当前账号无权访问该页面，且没有其他可访问的菜单。')
      return false
    }
    var redirectUrl = ctx.baseURL + target
    // 预览 HTML 本身受令牌拦截器保护，sessionStorage 不会自动随页面请求发送。
    if (target.indexOf('/preview') === 0) {
      var token = safeGetToken()
      if (token && redirectUrl.indexOf('token=') < 0) {
        redirectUrl += (redirectUrl.indexOf('?') >= 0 ? '&' : '?') + 'token=' + encodeURIComponent(token)
      }
    }
    location.replace(redirectUrl)
    return false
  }

  function menuUrl(ctx, item) {
    var path = String(item.path || '').trim()
    if (/^https?:\/\//i.test(path)) {
      return path
    }
    var url = ctx.baseURL + internalPath(path)
    if (item.target === '_blank') {
      var token = safeGetToken()
      if (token) {
        url += (url.indexOf('?') >= 0 ? '&' : '?') + 'token=' + encodeURIComponent(token)
      }
    }
    return url
  }

  function startMenuEnhancement(ctx, user) {
    if (!user.degraded && Array.isArray(user.menuItems)) {
      renderSidebar(ctx, user)
    }
    renderToolbarAccount(ctx, user)
    if (menuObserver || !global.MutationObserver) {
      return
    }
    menuObserver = new MutationObserver(function () {
      if (menuTimer) {
        clearTimeout(menuTimer)
      }
      menuTimer = setTimeout(function () {
        menuTimer = null
        if (!user.degraded && Array.isArray(user.menuItems)) {
          renderSidebar(ctx, user)
        }
        renderToolbarAccount(ctx, user)
      }, 80)
    })
    menuObserver.observe(document.body, { childList: true, subtree: true })
  }

  function ensureSidebarStyles() {
    if (document.getElementById('lr-sidebar-styles')) {
      return
    }
    var style = document.createElement('style')
    style.id = 'lr-sidebar-styles'
    style.textContent = [
      '#lr-sidebar-menu{border:0;padding:8px 0;max-height:calc(100% - 96px);overflow-y:auto;overflow-x:hidden}',
      '#lr-sidebar-menu .lr-menu-group{margin:2px 0}',
      '#lr-sidebar-menu .lr-menu-group-button{width:100%;height:40px;display:flex;align-items:center;gap:10px;padding:0 20px;border:0;background:transparent;color:#3f3f3f;cursor:pointer;text-align:left;font:inherit}',
      '#lr-sidebar-menu .lr-menu-group-button:hover{background:rgba(0,0,0,.035)}',
      '#lr-sidebar-menu .lr-menu-children{list-style:none;margin:0;padding:0}',
      '#lr-sidebar-menu .lr-menu-leaf{padding-left:20px!important;height:38px!important;line-height:38px!important;margin:2px 8px!important;width:calc(100% - 16px);border-radius:6px!important}',
      '#lr-sidebar-menu .lr-menu-children .lr-menu-leaf{padding-left:44px!important}',
      '#lr-sidebar-menu .lr-menu-icon{width:18px;min-width:18px;display:inline-flex;align-items:center;justify-content:center;font-size:16px;line-height:1}',
      '#lr-sidebar-menu .lr-menu-label{flex:1;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}',
      '#lr-sidebar-menu .lr-menu-arrow{font-size:12px;color:#999;transition:transform .2s}',
      '#lr-sidebar-menu .lr-menu-group.collapsed .lr-menu-arrow{transform:rotate(-90deg)}',
      '#lr-sidebar-menu .lr-menu-group.collapsed .lr-menu-children{display:none}',
      '#lr-sidebar-menu .lr-menu-leaf.ant-menu-item-selected{background:#e6f4ff!important;color:#1677ff!important}',
      '#lr-sidebar-menu .lr-menu-leaf:hover{background:rgba(0,0,0,.04)!important}',
      '.ant-layout-sider-collapsed #lr-sidebar-menu .lr-menu-label,.ant-layout-sider-collapsed #lr-sidebar-menu .lr-menu-arrow{display:none}',
      '.ant-layout-sider-collapsed #lr-sidebar-menu .lr-menu-group-button,.ant-layout-sider-collapsed #lr-sidebar-menu .lr-menu-leaf{padding-left:0!important;justify-content:center}',
      '.ant-layout-sider-collapsed #lr-sidebar-menu .lr-menu-children{display:none!important}'
    ].join('')
    document.head.appendChild(style)
  }

  function systemTabForItem(item) {
    if (item.menuKey === 'system_user') {
      return 'users'
    }
    if (item.menuKey === 'system_role') {
      return 'roles'
    }
    if (item.menuKey === 'system_menu') {
      return 'menus'
    }
    return ''
  }

  function openSystemConsole(ctx, item) {
    var tab = systemTabForItem(item)
    if (!tab) {
      return
    }
    var content = document.querySelector('.ws-content')
    if (!content) {
      location.href = menuUrl(ctx, item)
      return
    }
    activeSystemTab = tab
    var inner = content.querySelector('.ws-content__inner')
    if (inner) {
      inner.style.display = 'none'
    }
    if (!systemConsoleHost || systemConsoleHost.parentNode !== content) {
      if (systemConsoleHost && systemConsoleHost.parentNode) {
        systemConsoleHost.parentNode.removeChild(systemConsoleHost)
      }
      systemConsoleHost = document.createElement('div')
      systemConsoleHost.id = 'lr-system-console-host'
      systemConsoleHost.style.cssText = 'position:absolute;inset:0;z-index:15;background:#f5f7fb;'
      var frame = document.createElement('iframe')
      frame.title = '系统管理'
      frame.style.cssText = 'width:100%;height:100%;border:0;display:block;background:#f5f7fb;'
      systemConsoleHost.appendChild(frame)
      content.appendChild(systemConsoleHost)
    }
    content.style.position = content.style.position || 'relative'
    var frame = systemConsoleHost.querySelector('iframe')
    var nextUrl = ctx.baseURL + '/system_console?embed=1&tab=' + encodeURIComponent(tab)
    if (frame.getAttribute('src') !== nextUrl) {
      frame.setAttribute('src', nextUrl)
    }
    renderSidebar(ctx, currentUser)
  }

  function leaveSystemConsole() {
    activeSystemTab = ''
    if (systemConsoleHost && systemConsoleHost.parentNode) {
      systemConsoleHost.parentNode.removeChild(systemConsoleHost)
    }
    systemConsoleHost = null
    var content = document.querySelector('.ws-content')
    var inner = content && content.querySelector('.ws-content__inner')
    if (inner) {
      inner.style.display = ''
    }
  }

  function createSidebarIcon(item) {
    var icon = document.createElement('i')
    icon.className = 'iconfont lr-menu-icon ' + String(item.icon || 'icon-menu').replace(/[^a-zA-Z0-9_-]/g, '')
    icon.setAttribute('aria-hidden', 'true')
    return icon
  }

  function createSidebarLeaf(ctx, item, nested) {
    var node = document.createElement('li')
    node.className = 'ant-menu-item lr-menu-leaf'
    node.setAttribute('data-menu-key', item.menuKey || '')
    node.setAttribute('data-menu-id', menuUrl(ctx, item))
    node.setAttribute('role', 'menuitem')
    node.setAttribute('tabindex', '0')
    node.setAttribute('title', item.menuName || item.path || '')
    node.appendChild(createSidebarIcon(item))
    var label = document.createElement('span')
    label.className = 'lr-menu-label'
    label.textContent = item.menuName || item.path || ''
    node.appendChild(label)
    if (nested) {
      node.setAttribute('data-lr-nested-menu', 'true')
    }
    var systemTab = systemTabForItem(item)
    if (systemTab) {
      node.setAttribute('data-system-tab', systemTab)
    }
    var select = function () {
      if (systemTab) {
        openSystemConsole(ctx, item)
        return
      }
      leaveSystemConsole()
      if (item.target === '_blank') {
        global.open(menuUrl(ctx, item), '_blank', 'noopener,noreferrer')
      } else {
        location.href = menuUrl(ctx, item)
      }
    }
    node.addEventListener('click', select)
    node.addEventListener('keydown', function (event) {
      if (event.key === 'Enter' || event.key === ' ') {
        event.preventDefault()
        select()
      }
    })
    return node
  }

  function createSidebarGroup(ctx, item, children) {
    var node = document.createElement('li')
    node.className = 'lr-menu-group'
    node.setAttribute('data-menu-group', item.menuKey || '')
    var hasStoredState = Object.prototype.hasOwnProperty.call(expandedGroups, item.menuKey)
    var defaultExpanded = children.some(function (child) {
      return pathMatches(relativePath(ctx), child.path)
    })
    var expanded = hasStoredState ? expandedGroups[item.menuKey] : defaultExpanded
    if (!expanded) {
      node.classList.add('collapsed')
    }
    var button = document.createElement('button')
    button.type = 'button'
    button.className = 'lr-menu-group-button'
    button.setAttribute('aria-expanded', expanded ? 'true' : 'false')
    button.appendChild(createSidebarIcon(item))
    var label = document.createElement('span')
    label.className = 'lr-menu-label'
    label.textContent = item.menuName || item.path || ''
    button.appendChild(label)
    var arrow = document.createElement('i')
    arrow.className = 'lr-menu-arrow'
    arrow.textContent = '▾'
    arrow.setAttribute('aria-hidden', 'true')
    button.appendChild(arrow)
    button.addEventListener('click', function () {
      var collapsed = node.classList.toggle('collapsed')
      expandedGroups[item.menuKey] = !collapsed
      button.setAttribute('aria-expanded', collapsed ? 'false' : 'true')
      sidebarSignature = ''
    })
    node.appendChild(button)
    var list = document.createElement('ul')
    list.className = 'lr-menu-children'
    children.forEach(function (child) {
      list.appendChild(createSidebarLeaf(ctx, child, true))
    })
    node.appendChild(list)
    return node
  }

  function renderSidebar(ctx, user) {
    var menu = document.querySelector('.ws-menu')
    if (!menu) {
      return
    }
    var items = visibleMenuItems(user).slice().sort(function (a, b) {
      return (a.sort == null ? 0 : a.sort) - (b.sort == null ? 0 : b.sort)
    })
    var signature = JSON.stringify({
      items: items,
      path: relativePath(ctx),
      expanded: expandedGroups,
      systemTab: activeSystemTab
    })
    if (signature === sidebarSignature && document.getElementById('lr-sidebar-menu')) {
      return
    }
    sidebarSignature = signature
    ensureSidebarStyles()
    menu.style.display = 'none'
    var sidebarMenu = document.getElementById('lr-sidebar-menu')
    if (!sidebarMenu) {
      sidebarMenu = document.createElement('ul')
      sidebarMenu.id = 'lr-sidebar-menu'
      sidebarMenu.className = 'ant-menu ant-menu-root ant-menu-inline ant-menu-light'
      sidebarMenu.setAttribute('role', 'menu')
      menu.parentNode.insertBefore(sidebarMenu, menu.nextSibling)
    }
    sidebarMenu.innerHTML = ''

    var byKey = {}
    var children = {}
    var roots = []
    items.forEach(function (item) {
      byKey[item.menuKey] = item
    })
    items.forEach(function (item) {
      if (item.parentKey && byKey[item.parentKey]) {
        if (!children[item.parentKey]) {
          children[item.parentKey] = []
        }
        children[item.parentKey].push(item)
      } else {
        roots.push(item)
      }
    })

    roots.forEach(function (item) {
      var childItems = children[item.menuKey] || []
      if (childItems.length || !internalPath(item.path)) {
        if (!childItems.length) {
          return
        }
        sidebarMenu.appendChild(createSidebarGroup(ctx, item, childItems))
      } else {
        sidebarMenu.appendChild(createSidebarLeaf(ctx, item, false))
      }
    })

    var rel = relativePath(ctx)
    Array.prototype.forEach.call(sidebarMenu.querySelectorAll('.lr-menu-leaf'), function (node) {
      var item = byKey[node.getAttribute('data-menu-key')]
      var selected = item && pathMatches(rel, item.path)
      if (activeSystemTab && node.getAttribute('data-system-tab') === activeSystemTab) {
        selected = true
      }
      node.classList.toggle('ant-menu-item-selected', !!selected)
    })
  }

  function ensureAccountStyles() {
    if (document.getElementById('lr-account-styles')) {
      return
    }
    var style = document.createElement('style')
    style.id = 'lr-account-styles'
    style.textContent = [
      '.ws-toolbar__locale{display:none!important}',
      '#lr-account-entry{position:relative;display:flex;align-items:center;margin-left:8px;z-index:1200;font-family:inherit}',
      '#lr-account-toggle{height:34px;display:flex;align-items:center;gap:8px;padding:0 10px;border:1px solid transparent;border-radius:6px;background:transparent;color:#3f3f3f;font:inherit;font-size:13px;cursor:pointer;max-width:240px}',
      '#lr-account-toggle:hover,#lr-account-toggle[aria-expanded="true"]{background:rgba(0,0,0,.04);border-color:#f0f0f0}',
      '.lr-account-avatar{width:26px;height:26px;min-width:26px;display:inline-flex;align-items:center;justify-content:center;border-radius:50%;background:#e6f4ff;color:#1677ff;font-size:13px;font-weight:600}',
      '.lr-account-name{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}',
      '.lr-account-caret{color:#8c8c8c;font-size:11px;margin-left:2px}',
      '#lr-account-menu{position:absolute;top:calc(100% + 8px);right:0;width:172px;padding:6px;border:1px solid #f0f0f0;border-radius:8px;background:#fff;box-shadow:0 8px 24px rgba(0,0,0,.14);font-family:inherit}',
      '#lr-account-menu[hidden]{display:none}',
      '.lr-account-menu-item{width:100%;height:34px;padding:0 10px;border:0;border-radius:5px;background:transparent;color:#3f3f3f;font:inherit;font-size:13px;text-align:left;cursor:pointer}',
      '.lr-account-menu-item:hover{background:#f5f5f5}',
      '.lr-account-menu-item.danger{color:#dc2626}',
      '.lr-account-menu-separator{height:1px;margin:5px 4px;background:#f0f0f0}',
      '.lr-account-modal-mask{position:fixed;inset:0;z-index:100000;display:flex;align-items:center;justify-content:center;padding:20px;background:rgba(17,24,39,.45);font-family:inherit}',
      '.lr-account-modal-mask[hidden]{display:none}',
      '.lr-account-modal{width:420px;max-width:100%;max-height:88vh;overflow:auto;border-radius:12px;background:#fff;box-shadow:0 20px 60px rgba(0,0,0,.25)}',
      '.lr-account-modal-header{display:flex;align-items:center;justify-content:space-between;padding:18px 22px 0}',
      '.lr-account-modal-title{font-size:16px;font-weight:600;color:#1f2937}',
      '.lr-account-modal-close{width:28px;height:28px;border:0;border-radius:5px;background:transparent;color:#6b7280;font-size:20px;line-height:1;cursor:pointer}',
      '.lr-account-modal-close:hover{background:#f3f4f6}',
      '.lr-account-modal-body{padding:16px 22px 4px}',
      '.lr-account-identity{margin-bottom:16px;padding:10px 12px;border-radius:6px;background:#f5f7fb;color:#6b7280;font-size:13px;overflow-wrap:anywhere}',
      '.lr-account-field{margin-bottom:14px}',
      '.lr-account-field label{display:block;margin-bottom:6px;color:#374151;font-size:13px}',
      '.lr-account-field input{width:100%;height:36px;padding:0 10px;border:1px solid #d1d5db;border-radius:6px;background:#fff;color:#1f2937;font:inherit;font-size:13px;outline:none}',
      '.lr-account-field input:focus{border-color:#2563eb;box-shadow:0 0 0 3px rgba(37,99,235,.12)}',
      '.lr-account-tip{margin:-4px 0 14px;color:#9ca3af;font-size:12px;line-height:1.6}',
      '.lr-account-error{display:none;margin:0 22px 14px;padding:9px 11px;border-radius:6px;background:#fef2f2;color:#b91c1c;font-size:13px}',
      '.lr-account-error.show{display:block}',
      '.lr-account-modal-footer{display:flex;justify-content:flex-end;gap:10px;padding:14px 22px 20px;border-top:1px solid #f0f1f3;margin-top:12px}',
      '.lr-account-btn{height:34px;padding:0 16px;border:1px solid #d1d5db;border-radius:6px;background:#fff;color:#374151;font:inherit;font-size:13px;cursor:pointer}',
      '.lr-account-btn.primary{border-color:#2563eb;background:#2563eb;color:#fff}',
      '.lr-account-btn:disabled{opacity:.6;cursor:not-allowed}',
      '.lr-account-toast{position:fixed;left:50%;top:24px;z-index:100001;transform:translateX(-50%);padding:10px 18px;border-radius:8px;background:#111827;color:#fff;font-family:inherit;font-size:13px;line-height:1.5;box-shadow:0 8px 24px rgba(0,0,0,.18)}',
      '.lr-account-toast.error{background:#b91c1c}'
    ].join('')
    document.head.appendChild(style)
  }

  function accountElement(tag, className, text) {
    var node = document.createElement(tag)
    if (className) {
      node.className = className
    }
    if (text !== undefined && text !== null) {
      node.textContent = text
    }
    return node
  }

  function accountDisplayName() {
    return currentUser && (currentUser.nickname || currentUser.username) || '当前用户'
  }

  function setAccountText(node, text) {
    if (node.textContent !== text) {
      node.textContent = text
    }
  }

  function closeAccountMenu() {
    var menu = document.getElementById('lr-account-menu')
    var toggle = document.getElementById('lr-account-toggle')
    if (menu) {
      menu.hidden = true
    }
    if (toggle) {
      toggle.setAttribute('aria-expanded', 'false')
    }
  }

  function toggleAccountMenu() {
    var menu = document.getElementById('lr-account-menu')
    var toggle = document.getElementById('lr-account-toggle')
    if (!menu || !toggle) {
      return
    }
    menu.hidden = !menu.hidden
    toggle.setAttribute('aria-expanded', menu.hidden ? 'false' : 'true')
  }

  function createToolbarAccount(ctx) {
    var entry = accountElement('div', '', '')
    entry.id = 'lr-account-entry'
    var toggle = accountElement('button', '', '')
    toggle.id = 'lr-account-toggle'
    toggle.type = 'button'
    toggle.setAttribute('aria-haspopup', 'menu')
    toggle.setAttribute('aria-expanded', 'false')
    toggle.appendChild(accountElement('span', 'lr-account-avatar', '用'))
    toggle.appendChild(accountElement('span', 'lr-account-name', '当前用户'))
    toggle.appendChild(accountElement('span', 'lr-account-caret', '▾'))
    toggle.addEventListener('click', toggleAccountMenu)

    var menu = accountElement('div', '', '')
    menu.id = 'lr-account-menu'
    menu.setAttribute('role', 'menu')
    menu.hidden = true
    ;[
      { action: 'profile', text: '个人资料' },
      { action: 'password', text: '修改密码' }
    ].forEach(function (item) {
      var button = accountElement('button', 'lr-account-menu-item', item.text)
      button.type = 'button'
      button.setAttribute('role', 'menuitem')
      button.addEventListener('click', function () {
        closeAccountMenu()
        openAccountDialog(ctx, item.action)
      })
      menu.appendChild(button)
    })
    menu.appendChild(accountElement('div', 'lr-account-menu-separator'))
    var logout = accountElement('button', 'lr-account-menu-item danger', '退出登录')
    logout.type = 'button'
    logout.setAttribute('role', 'menuitem')
    logout.addEventListener('click', function () {
      closeAccountMenu()
      logoutRequest(ctx)
    })
    menu.appendChild(logout)
    entry.appendChild(toggle)
    entry.appendChild(menu)
    return entry
  }

  function renderToolbarAccount(ctx, user) {
    var toolbar = document.querySelector('.ws-toolbar')
    if (!toolbar) {
      return
    }
    var legacyBar = document.getElementById('lr-auth-fab')
    if (legacyBar && legacyBar.parentNode) {
      legacyBar.parentNode.removeChild(legacyBar)
    }
    // 保留 UMD 的虚拟 DOM 节点，仅用 CSS 隐藏，避免其更新时清理外部插入的账号入口。
    ensureAccountStyles()
    var entry = document.getElementById('lr-account-entry')
    if (!entry || entry.parentNode !== toolbar) {
      if (entry && entry.parentNode) {
        entry.parentNode.removeChild(entry)
      }
      entry = createToolbarAccount(ctx)
      toolbar.appendChild(entry)
    }
    var name = currentUser && (currentUser.nickname || currentUser.username) || user && (user.nickname || user.username) || '当前用户'
    var nameNode = entry.querySelector('.lr-account-name')
    var avatarNode = entry.querySelector('.lr-account-avatar')
    setAccountText(nameNode, name)
    setAccountText(avatarNode, name.charAt(0) || '用')
    entry.setAttribute('title', name)
    bindAccountEvents(ctx)
  }

  function bindAccountEvents(ctx) {
    if (accountEventsBound) {
      return
    }
    accountEventsBound = true
    document.addEventListener('click', function (event) {
      var entry = document.getElementById('lr-account-entry')
      if (entry && !entry.contains(event.target)) {
        closeAccountMenu()
      }
    })
    document.addEventListener('keydown', function (event) {
      if (event.key !== 'Escape') {
        return
      }
      var mask = document.getElementById('lr-account-modal-mask')
      if (mask && !mask.hidden) {
        closeAccountDialog()
      } else {
        closeAccountMenu()
      }
    })
  }

  function accountField(label, id, type, autocomplete) {
    var wrapper = accountElement('div', 'lr-account-field')
    var labelNode = accountElement('label', '', label)
    labelNode.setAttribute('for', id)
    var input = document.createElement('input')
    input.id = id
    input.type = type
    input.setAttribute('autocomplete', autocomplete)
    if (type === 'password') {
      input.setAttribute('minlength', '6')
    } else {
      input.setAttribute('maxlength', '128')
    }
    wrapper.appendChild(labelNode)
    wrapper.appendChild(input)
    return wrapper
  }

  function ensureAccountDialog(ctx) {
    var mask = document.getElementById('lr-account-modal-mask')
    if (mask) {
      return mask
    }
    mask = accountElement('div', 'lr-account-modal-mask')
    mask.id = 'lr-account-modal-mask'
    mask.hidden = true
    var modal = accountElement('div', 'lr-account-modal')
    modal.setAttribute('role', 'dialog')
    modal.setAttribute('aria-modal', 'true')
    modal.setAttribute('aria-labelledby', 'lr-account-modal-title')
    var header = accountElement('div', 'lr-account-modal-header')
    var title = accountElement('div', 'lr-account-modal-title', '个人资料')
    title.id = 'lr-account-modal-title'
    var close = accountElement('button', 'lr-account-modal-close', '×')
    close.type = 'button'
    close.setAttribute('aria-label', '关闭')
    close.addEventListener('click', closeAccountDialog)
    header.appendChild(title)
    header.appendChild(close)
    var body = accountElement('div', 'lr-account-modal-body')
    body.id = 'lr-account-modal-body'
    var error = accountElement('div', 'lr-account-error')
    error.id = 'lr-account-error'
    error.setAttribute('role', 'alert')
    var footer = accountElement('div', 'lr-account-modal-footer')
    var cancel = accountElement('button', 'lr-account-btn', '取消')
    cancel.type = 'button'
    cancel.addEventListener('click', closeAccountDialog)
    var save = accountElement('button', 'lr-account-btn primary', '保存')
    save.type = 'button'
    save.id = 'lr-account-save'
    save.addEventListener('click', function () {
      submitAccountDialog(ctx)
    })
    footer.appendChild(cancel)
    footer.appendChild(save)
    modal.appendChild(header)
    modal.appendChild(body)
    modal.appendChild(error)
    modal.appendChild(footer)
    mask.appendChild(modal)
    mask.addEventListener('click', function (event) {
      if (event.target === mask) {
        closeAccountDialog()
      }
    })
    body.addEventListener('keydown', function (event) {
      if (event.key === 'Enter' && event.target.tagName === 'INPUT') {
        event.preventDefault()
        save.click()
      }
    })
    document.body.appendChild(mask)
    return mask
  }

  function openAccountDialog(ctx, mode) {
    var mask = ensureAccountDialog(ctx)
    var body = document.getElementById('lr-account-modal-body')
    var title = document.getElementById('lr-account-modal-title')
    var save = document.getElementById('lr-account-save')
    var error = document.getElementById('lr-account-error')
    body.innerHTML = ''
    error.className = 'lr-account-error'
    error.textContent = ''
    accountDialogMode = mode
    body.appendChild(accountElement('div', 'lr-account-identity',
      '当前账号：' + (currentUser && currentUser.username || '')))
    if (mode === 'password') {
      title.textContent = '修改密码'
      save.textContent = '修改密码'
      body.appendChild(accountField('原密码', 'lr-old-password', 'password', 'current-password'))
      body.appendChild(accountField('新密码', 'lr-new-password', 'password', 'new-password'))
      body.appendChild(accountField('确认新密码', 'lr-confirm-password', 'password', 'new-password'))
      body.appendChild(accountElement('div', 'lr-account-tip', '新密码至少 6 位；修改成功后需要重新登录。'))
    } else {
      title.textContent = '个人资料'
      save.textContent = '保存'
      var nickname = accountField('昵称', 'lr-profile-nickname', 'text', 'nickname')
      var input = nickname.querySelector('input')
      input.value = currentUser && currentUser.nickname || currentUser && currentUser.username || ''
      body.appendChild(nickname)
    }
    save.disabled = false
    mask.hidden = false
    setTimeout(function () {
      var first = body.querySelector('input')
      if (first) {
        first.focus()
      }
    }, 0)
  }

  function closeAccountDialog() {
    var mask = document.getElementById('lr-account-modal-mask')
    var body = document.getElementById('lr-account-modal-body')
    if (body) {
      body.innerHTML = ''
    }
    if (mask) {
      mask.hidden = true
    }
    accountDialogMode = ''
  }

  function showAccountDialogError(message) {
    var error = document.getElementById('lr-account-error')
    if (!error) {
      return
    }
    error.textContent = message
    error.className = 'lr-account-error show'
  }

  function accountApi(ctx, path, method, payload) {
    var headers = {}
    var token = safeGetToken()
    if (token) {
      headers[HEADER_NAME] = token
    }
    headers['Content-Type'] = 'application/json'
    return fetch(ctx.baseURL + path, {
      method: method,
      headers: headers,
      body: JSON.stringify(payload),
      credentials: 'same-origin',
      cache: 'no-store'
    })
      .then(function (response) {
        return response.json().catch(function () {
          return null
        })
      })
      .then(function (body) {
        if (!body || body.code !== 0) {
          throw new Error(body && body.message || '请求失败')
        }
        return body.data
      })
  }

  function showAccountToast(message, isError) {
    var toast = document.getElementById('lr-account-toast')
    if (!toast) {
      toast = accountElement('div', 'lr-account-toast')
      toast.id = 'lr-account-toast'
      document.body.appendChild(toast)
    }
    toast.textContent = message
    toast.className = 'lr-account-toast' + (isError ? ' error' : '')
    if (accountToastTimer) {
      clearTimeout(accountToastTimer)
    }
    accountToastTimer = setTimeout(function () {
      if (toast.parentNode) {
        toast.parentNode.removeChild(toast)
      }
      accountToastTimer = null
    }, 2600)
  }

  function submitAccountDialog(ctx) {
    var mode = accountDialogMode
    var save = document.getElementById('lr-account-save')
    if (!mode || !save || save.disabled) {
      return
    }
    var path
    var payload
    if (mode === 'password') {
      var oldPassword = document.getElementById('lr-old-password').value
      var newPassword = document.getElementById('lr-new-password').value
      var confirmPassword = document.getElementById('lr-confirm-password').value
      if (!oldPassword) {
        showAccountDialogError('请输入原密码')
        return
      }
      if (newPassword.length < 6) {
        showAccountDialogError('新密码长度不能少于 6 位')
        return
      }
      if (newPassword !== confirmPassword) {
        showAccountDialogError('两次输入的新密码不一致')
        return
      }
      path = '/system/auth/password'
      payload = { oldPassword: oldPassword, newPassword: newPassword }
    } else {
      var nickname = document.getElementById('lr-profile-nickname').value.trim()
      if (!nickname) {
        showAccountDialogError('昵称不能为空')
        return
      }
      if (nickname.length > 128) {
        showAccountDialogError('昵称长度不能超过 128 个字符')
        return
      }
      path = '/system/auth/profile'
      payload = { nickname: nickname }
    }
    save.disabled = true
    save.textContent = '保存中…'
    accountApi(ctx, path, 'PUT', payload)
      .then(function (data) {
        closeAccountDialog()
        if (mode === 'password') {
          showAccountToast('密码修改成功，请重新登录')
          setTimeout(function () {
            logoutRequest(ctx)
          }, 500)
        } else {
          currentUser = data || currentUser
          renderToolbarAccount(ctx, currentUser)
          showAccountToast('个人资料已更新')
        }
      })
      .catch(function (error) {
        save.disabled = false
        save.textContent = mode === 'password' ? '修改密码' : '保存'
        showAccountDialogError(error.message || '保存失败，请稍后重试')
      })
  }

  function logoutRequest(ctx) {
    var token = safeGetToken()
    var headers = {}
    if (token) {
      headers[HEADER_NAME] = token
    }
    fetch(ctx.baseURL + '/system/auth/logout', {
      method: 'POST',
      headers: headers,
      credentials: 'same-origin'
    })
      .catch(function () {
        /* 无状态令牌，请求失败也继续本地登出 */
      })
      .then(function () {
        safeRemoveToken()
        location.replace(ctx.baseURL + '/login')
      })
  }

  function showBlockedOverlay(message) {
    if (document.getElementById('lr-auth-blocked')) {
      return
    }
    var mask = document.createElement('div')
    mask.id = 'lr-auth-blocked'
    mask.style.cssText = 'position:fixed;inset:0;z-index:99998;background:#f5f7fb;display:flex;align-items:center;justify-content:center;padding:24px;font-family:inherit;'
    var box = document.createElement('div')
    box.style.cssText = 'max-width:420px;padding:28px 32px;border-radius:12px;background:#fff;box-shadow:0 12px 40px rgba(0,0,0,.12);color:#333;line-height:1.7;text-align:center;font-size:14px;'
    var title = document.createElement('div')
    title.textContent = '无权访问'
    title.style.cssText = 'font-size:18px;font-weight:600;margin-bottom:12px;color:#d46b08;'
    var desc = document.createElement('div')
    desc.textContent = message
    box.appendChild(title)
    box.appendChild(desc)
    mask.appendChild(box)
    document.body.appendChild(mask)
  }

  global.LuckReportAuthGuard = {
    bootstrap: bootstrap,
    getCurrentUser: function () {
      return currentUser
    },
    getContext: function () {
      return currentCtx
    },
    tokenKey: TOKEN_KEY,
    headerName: HEADER_NAME
  }
})(window)
