import { spawnSync } from 'node:child_process'
import { rmSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const removeData = process.argv.includes('--remove-data')

const args = ['compose', 'down', '--rmi', 'local']
if (removeData) args.push('--volumes')
const result = spawnSync('docker', args, { cwd: root, stdio: 'inherit' })
if (result.error || result.status !== 0) {
  console.error('La désinstallation a échoué : Docker est-il démarré ?')
  process.exit(1)
}

if (process.platform === 'win32') {
  spawnSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', join(root, 'scripts', 'shortcut.ps1'), '-Remove'], { stdio: 'inherit' })
  if (removeData && process.env.LOCALAPPDATA) rmSync(join(process.env.LOCALAPPDATA, 'Arbora Serveur'), { recursive: true, force: true })
}

console.log(removeData ? 'Arbora et toutes ses données sont supprimés.' : 'Arbora est arrêté. Vos données sont conservées : relancez npm run install:server pour le redémarrer. Utilisez --remove-data pour les supprimer.')
