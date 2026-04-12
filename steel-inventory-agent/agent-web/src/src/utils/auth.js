const TOKEN_KEY = 'steel_token'
const USER_KEY = 'steel_user'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken(token) {
  localStorage.setItem(TOKEN_KEY, token)
}

export function removeToken() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

export function getUser() {
  const s = localStorage.getItem(USER_KEY)
  return s ? JSON.parse(s) : null
}

export function setUser(user) {
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function getPermissions() {
  const user = getUser()
  return user ? (user.permissions || []) : []
}

export function hasPerm(permCode) {
  const perms = getPermissions()
  if (perms.includes('*')) return true
  if (perms.includes(permCode)) return true
  for (const p of perms) {
    if (p.endsWith(':*')) {
      const mod = p.substring(0, p.indexOf(':'))
      if (permCode.startsWith(mod + ':')) return true
    }
  }
  return false
}
