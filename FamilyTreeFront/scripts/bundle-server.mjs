import { execFileSync } from 'node:child_process'
import { createHash } from 'node:crypto'
import { chmodSync, cpSync, existsSync, mkdirSync, rmSync, writeFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const front = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const back = resolve(front, '..', 'FamilyTreeBack')
const out = join(front, 'src-tauri', 'resources')
const modules = [
  'java.base',
  'java.compiler',
  'java.desktop',
  'java.instrument',
  'java.logging',
  'java.management',
  'java.naming',
  'java.net.http',
  'java.prefs',
  'java.rmi',
  'java.scripting',
  'java.security.jgss',
  'java.security.sasl',
  'java.sql',
  'java.xml',
  'jdk.crypto.ec',
  'jdk.unsupported',
].join(',')

function run(command, args, cwd) {
  execFileSync(command, args, { cwd, stdio: 'inherit', shell: process.platform === 'win32' })
}

function hasCommand(command) {
  try {
    execFileSync(command, ['-version'], { stdio: 'ignore', shell: process.platform === 'win32' })
    return true
  } catch {
    return false
  }
}

mkdirSync(out, { recursive: true })
for (const name of ['web', 'jre', 'arbora-server.jar', 'cloudflared', 'cloudflared.exe']) rmSync(join(out, name), { recursive: true, force: true })

run('npm', ['run', 'build'], front)
cpSync(join(front, 'dist'), join(out, 'web'), { recursive: true })

if (hasCommand('mvn')) {
  run('mvn', ['-q', '-DskipTests', 'package'], back)
} else {
  run(
    'docker',
    ['run', '--rm', '-v', `${back}:/app`, '-v', 'arbora-m2:/root/.m2', '-w', '/app', 'maven:3.9-eclipse-temurin-21', 'mvn', '-q', '-DskipTests', 'package'],
    back,
  )
}
const jar = join(back, 'target', 'FamilyTreeBack-0.0.1-SNAPSHOT.jar')
if (!existsSync(jar)) throw new Error(`Jar introuvable : ${jar}`)
cpSync(jar, join(out, 'arbora-server.jar'))

run(
  'jlink',
  ['--add-modules', modules, '--strip-debug', '--no-header-files', '--no-man-pages', '--compress', 'zip-6', '--output', join(out, 'jre')],
  front,
)

const CLOUDFLARED_VERSION = '2026.11.1'
const cloudflared = {
  win32: { file: 'cloudflared-windows-amd64.exe', target: 'cloudflared.exe', sha256: '341deda3db5ec498a0482254d6c38c0b7cf01a30c37bb5dd95d2216d08955e35' },
  linux: { file: 'cloudflared-linux-amd64', target: 'cloudflared', sha256: '97bb3b02d23a5980fc9c15a1a270e692da1923f103f920d5b16d4931d5ab55e7' },
}[process.platform]

if (cloudflared) {
  const response = await fetch(`https://github.com/cloudflare/cloudflared/releases/download/${CLOUDFLARED_VERSION}/${cloudflared.file}`)
  if (!response.ok) throw new Error(`Téléchargement de cloudflared impossible : ${response.status}`)
  const bytes = Buffer.from(await response.arrayBuffer())
  const actual = createHash('sha256').update(bytes).digest('hex')
  if (actual !== cloudflared.sha256) throw new Error(`Empreinte de cloudflared inattendue : ${actual}`)
  const target = join(out, cloudflared.target)
  writeFileSync(target, bytes)
  chmodSync(target, 0o755)
} else {
  console.warn("cloudflared n'est pas intégré pour cette plateforme : le tunnel sera indisponible.")
}
