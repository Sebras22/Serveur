const invoke = window.__TAURI__.core.invoke
const form = document.getElementById('form')
const status = document.getElementById('status')
const state = document.getElementById('state')
const fields = ['publicUrl', 'tunnelToken', 'googleClientId']
const tailscaleSection = document.getElementById('tailscale')
const cloudflareSection = document.getElementById('cloudflare')
const tailscaleHelp = document.getElementById('tailscaleHelp')
const downloadButton = document.getElementById('downloadTailscale')
const originsList = document.getElementById('origins')
const enableLink = /https:\/\/login\.tailscale\.com\/\S+/

function selectedMode() {
  const checked = form.querySelector('input[name="shareMode"]:checked')
  return checked ? checked.value : 'none'
}

function refreshSections(installed) {
  const mode = selectedMode()
  tailscaleSection.hidden = mode !== 'tailscale'
  cloudflareSection.hidden = mode !== 'cloudflare'
  downloadButton.hidden = installed
  tailscaleHelp.textContent = installed
    ? "Tailscale est installé. Connectez-vous à Tailscale, puis enregistrez : l'adresse sera créée automatiquement."
    : "Installez Tailscale, connectez-vous (compte Google, Microsoft ou GitHub), puis revenez enregistrer."
}

let installed = false

function renderOrigins(publicUrl) {
  const origins = ['http://localhost:18080']
  if (publicUrl && publicUrl.startsWith('https://')) origins.push(publicUrl)
  originsList.replaceChildren(
    ...origins.map((origin) => {
      const item = document.createElement('li')
      item.textContent = origin
      return item
    }),
  )
}

document
  .getElementById('openGoogleConsole')
  .addEventListener('click', () => invoke('open_link', { url: 'https://console.cloud.google.com/apis/credentials' }))

async function poll() {
  try {
    const current = await invoke('get_status')
    installed = current.tailscaleInstalled
    renderOrigins(current.publicUrl)
    refreshSections(installed)
    const parts = []
    if (current.message) parts.push(current.message)
    state.replaceChildren()
    const text = parts.join(' ')
    const match = text.match(enableLink)
    state.append(document.createTextNode(text.replace(enableLink, '').trim()))
    if (match) {
      const button = document.createElement('button')
      button.type = 'button'
      button.className = 'secondary'
      button.textContent = 'Autoriser Funnel sur mon compte Tailscale'
      button.addEventListener('click', () => invoke('open_link', { url: match[0] }))
      state.append(document.createElement('br'), button)
    }
  } catch (error) {
    state.textContent = String(error)
  }
}

downloadButton.addEventListener('click', () => invoke('open_link', { url: 'https://tailscale.com/download' }))
form.querySelectorAll('input[name="shareMode"]').forEach((radio) => radio.addEventListener('change', () => refreshSections(installed)))

invoke('get_settings').then((s) => {
  fields.forEach((id) => {
    document.getElementById(id).value = s[id] || ''
  })
  document.getElementById('registrationOpen').checked = !!s.registrationOpen
  if (s.tunnelTokenSet) {
    document.getElementById('tunnelToken').placeholder = 'Jeton enregistré dans le coffre du système (laisser vide pour le conserver)'
  }
  const radio = form.querySelector(`input[name="shareMode"][value="${s.shareMode || 'none'}"]`)
  if (radio) radio.checked = true
  poll()
})

setInterval(poll, 3000)

form.addEventListener('submit', async (event) => {
  event.preventDefault()
  const settings = { shareMode: selectedMode(), registrationOpen: document.getElementById('registrationOpen').checked }
  fields.forEach((id) => {
    settings[id] = document.getElementById(id).value
  })
  try {
    await invoke('save_settings', { settings })
    if (settings.tunnelToken.trim()) {
      document.getElementById('tunnelToken').value = ''
      document.getElementById('tunnelToken').placeholder = 'Jeton enregistré dans le coffre du système (laisser vide pour le conserver)'
    }
    status.textContent = 'Enregistré. Le serveur redémarre.'
  } catch (error) {
    status.textContent = String(error)
  }
})
