import { spawnSync } from 'node:child_process'
import { randomBytes } from 'node:crypto'
import { existsSync, readFileSync, writeFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const envFile = join(root, '.env')
const example = join(root, '.env.example')

function fail(message) {
  console.error(message)
  process.exit(1)
}

function docker(args, options = {}) {
  return spawnSync('docker', args, { cwd: root, stdio: 'inherit', ...options })
}

const check = spawnSync('docker', ['info'], { stdio: 'ignore' })
if (check.error || check.status !== 0) {
  fail("Docker est introuvable ou n'est pas démarré. Installez Docker Desktop, lancez-le, puis recommencez.")
}

function parse(text) {
  const values = new Map()
  for (const line of text.split(/\r?\n/)) {
    const match = line.match(/^([A-Z_]+)=(.*)$/)
    if (match) values.set(match[1], match[2])
  }
  return values
}

if (!existsSync(envFile)) {
  const values = parse(readFileSync(example, 'utf8'))
  values.set('MYSQL_ROOT_PASSWORD', randomBytes(24).toString('hex'))
  values.set('MYSQL_PASSWORD', randomBytes(24).toString('hex'))
  values.set('JWT_SECRET', randomBytes(48).toString('hex'))
  const lines = [...values].map(([key, value]) => `${key}=${value}`)
  writeFileSync(envFile, lines.join('\n') + '\n', { mode: 0o600 })
  console.log('Fichier .env créé avec des mots de passe aléatoires.')
}

const env = parse(readFileSync(envFile, 'utf8'))
const port = env.get('PORT') || '3200'
const url = `http://127.0.0.1:${port}`

const up = docker(['compose', 'up', '-d', '--build'])
if (up.status !== 0) fail("Le démarrage de l'application a échoué.")

process.stdout.write("Attente du démarrage d'Arbora")
const deadline = Date.now() + 180_000
let ready = false
while (Date.now() < deadline) {
  try {
    const response = await fetch(`${url}/api/trees`, { signal: AbortSignal.timeout(3200) })
    if (response.status < 500) {
      ready = true
      break
    }
  } catch {}
  process.stdout.write('.')
  await new Promise((done) => setTimeout(done, 3200))
}
console.log('')
if (!ready) fail('Arbora ne répond pas. Consultez les journaux avec : npm run logs')

console.log(`Arbora est prêt : ${url}`)

if (process.platform === 'win32') {
  const shortcut = spawnSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', join(root, 'scripts', 'shortcut.ps1')], { stdio: 'inherit' })
  if (shortcut.status === 0) console.log('Raccourci « Arbora Serveur » créé sur le Bureau.')
  spawnSync('powershell', ['-NoProfile', '-WindowStyle', 'Hidden', '-ExecutionPolicy', 'Bypass', '-File', join(root, 'scripts', 'launch.ps1')], { stdio: 'inherit' })
} else {
  const opener = process.platform === 'darwin' ? ['open', [url]] : ['xdg-open', [url]]
  spawnSync(opener[0], opener[1], { stdio: 'ignore' })
}
