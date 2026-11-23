use std::fs;
use std::io::{Read, Write};
use std::net::{SocketAddr, TcpListener, TcpStream};
use std::path::{Path, PathBuf};
use std::process::{Child, Command, Stdio};
use std::sync::Mutex;
use std::thread;
use std::time::{Duration, Instant};

mod lifecycle;
mod secret;
mod tailscale;

use serde::{Deserialize, Serialize};
use tauri::menu::{MenuBuilder, MenuItemBuilder, SubmenuBuilder};
use tauri::{AppHandle, Manager, RunEvent, State, WebviewUrl, WebviewWindowBuilder};

const PREFERRED_PORT: u16 = 18080;
const GOOGLE_CONSOLE_URL: &str = "https://console.cloud.google.com/apis/credentials";

#[derive(Default)]
struct Runtime {
    server: Option<Child>,
    tunnel: Option<Child>,
    funnel: Option<PathBuf>,
    generation: u64,
    public_url: String,
    message: String,
}

struct Shared(Mutex<Runtime>);

#[derive(Serialize, Deserialize, Default, Clone)]
#[serde(rename_all = "camelCase", default)]
struct Settings {
    share_mode: String,
    public_url: String,
    #[serde(skip_serializing)]
    tunnel_token: String,
    google_client_id: String,
    registration_open: bool,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct SettingsView {
    share_mode: String,
    public_url: String,
    tunnel_token_set: bool,
    google_client_id: String,
    registration_open: bool,
}

#[cfg(unix)]
fn create_private_dir(dir: &Path) -> std::io::Result<()> {
    use std::os::unix::fs::DirBuilderExt;
    fs::DirBuilder::new().recursive(true).mode(0o700).create(dir)
}

#[cfg(not(unix))]
fn create_private_dir(dir: &Path) -> std::io::Result<()> {
    fs::create_dir_all(dir)
}

#[cfg(unix)]
fn open_private_file(file: &Path) -> std::io::Result<fs::File> {
    use std::os::unix::fs::OpenOptionsExt;
    fs::OpenOptions::new().write(true).create(true).truncate(true).mode(0o600).open(file)
}

#[cfg(not(unix))]
fn open_private_file(file: &Path) -> std::io::Result<fs::File> {
    fs::File::create(file)
}

fn plain(path: PathBuf) -> PathBuf {
    let text = path.to_string_lossy();
    match text.strip_prefix(r"\\?\") {
        Some(rest) => PathBuf::from(rest),
        None => path,
    }
}

fn data_dir(app: &AppHandle) -> Result<PathBuf, String> {
    let dir = plain(app.path().app_data_dir().map_err(|e| e.to_string())?.join("server"));
    create_private_dir(&dir).map_err(|e| e.to_string())?;
    Ok(dir)
}

fn resources_dir(app: &AppHandle) -> Result<PathBuf, String> {
    Ok(plain(app.path().resource_dir().map_err(|e| e.to_string())?.join("resources")))
}

fn load_or_create_secret(file: &Path) -> std::io::Result<String> {
    if let Ok(existing) = fs::read_to_string(file) {
        let trimmed = existing.trim();
        if trimmed.len() >= 32 {
            #[cfg(unix)]
            {
                use std::os::unix::fs::PermissionsExt;
                fs::set_permissions(file, fs::Permissions::from_mode(0o600))?;
            }
            return Ok(trimmed.to_string());
        }
    }
    let mut bytes = [0u8; 48];
    getrandom::getrandom(&mut bytes).map_err(|e| std::io::Error::new(std::io::ErrorKind::Other, e.to_string()))?;
    let secret: String = bytes.iter().map(|b| format!("{:02x}", b)).collect();
    let mut out = open_private_file(file)?;
    out.write_all(secret.as_bytes())?;
    Ok(secret)
}

fn read_settings(dir: &Path) -> Settings {
    let mut settings: Settings = fs::read_to_string(dir.join("settings.json"))
        .ok()
        .and_then(|text| serde_json::from_str(&text).ok())
        .unwrap_or_default();
    if settings.share_mode.is_empty() {
        settings.share_mode = if settings.tunnel_token.trim().is_empty() { "none" } else { "cloudflare" }.to_string();
    }
    settings
}

fn write_settings(dir: &Path, settings: &Settings) -> Result<(), String> {
    let text = serde_json::to_string_pretty(settings).map_err(|e| e.to_string())?;
    let mut out = open_private_file(&dir.join("settings.json")).map_err(|e| e.to_string())?;
    out.write_all(text.as_bytes()).map_err(|e| e.to_string())
}

fn migrate_legacy_token(dir: &Path) -> Result<(), String> {
    let mut settings = read_settings(dir);
    let legacy = settings.tunnel_token.trim().to_string();
    if legacy.is_empty() {
        return Ok(());
    }
    secret::store_tunnel_token(&legacy)?;
    settings.tunnel_token.clear();
    write_settings(dir, &settings)
}

fn trusted_proxy(settings: &Settings) -> &'static str {
    match settings.share_mode.as_str() {
        "cloudflare" => "cloudflare",
        "tailscale" => "tailscale",
        _ => "none",
    }
}

fn normalize_public_url(raw: &str) -> Result<String, String> {
    let trimmed = raw.trim().trim_end_matches('/');
    if trimmed.is_empty() {
        return Ok(String::new());
    }
    if !trimmed.starts_with("https://") || trimmed.len() < 12 || trimmed.contains(char::is_whitespace) {
        return Err("L'adresse publique doit commencer par https://".to_string());
    }
    Ok(trimmed.to_string())
}

fn valid_google_client_id(value: &str) -> bool {
    value.len() > 30
        && value.ends_with(".apps.googleusercontent.com")
        && value.chars().all(|c| c.is_ascii_alphanumeric() || c == '-' || c == '.' || c == '_')
}

fn pick_port() -> u16 {
    if TcpListener::bind(("127.0.0.1", PREFERRED_PORT)).is_ok() {
        return PREFERRED_PORT;
    }
    TcpListener::bind("127.0.0.1:0")
        .and_then(|l| l.local_addr())
        .map(|a| a.port())
        .unwrap_or(PREFERRED_PORT)
}

fn hide_console(command: &mut Command) {
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        command.creation_flags(0x0800_0000);
    }
    #[cfg(not(windows))]
    let _ = command;
}

fn exe_name(base: &str) -> String {
    if cfg!(windows) {
        format!("{}.exe", base)
    } else {
        base.to_string()
    }
}

fn start_server(resources: &Path, data: &Path, port: u16, settings: &Settings) -> Result<Child, String> {
    let secret = load_or_create_secret(&data.join("jwt.key")).map_err(|e| e.to_string())?;
    let local = format!("http://localhost:{}", port);
    let public = if settings.public_url.is_empty() { local.clone() } else { settings.public_url.clone() };
    let origins = format!("{},{},http://127.0.0.1:{}", local, public, port);
    let mut command = Command::new(resources.join("jre").join("bin").join(exe_name("java")));
    command
        .arg("-Xmx512m")
        .arg("-jar")
        .arg(resources.join("arbora-server.jar"))
        .env("SPRING_PROFILES_ACTIVE", "desktop")
        .env("ARBORA_PORT", port.to_string())
        .env("ARBORA_DATA", data)
        .env("ARBORA_WEB", resources.join("web"))
        .env("JWT_SECRET", secret)
        .env("APP_PUBLIC_URL", &public)
        .env("CORS_ORIGINS", origins)
        .env("COOKIE_SECURE", if public.starts_with("https://") { "true" } else { "false" })
        .env("REGISTRATION_OPEN", settings.registration_open.to_string())
        .env("GOOGLE_CLIENT_ID", settings.google_client_id.trim())
        .env("TRUSTED_PROXY", trusted_proxy(settings))
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null());
    hide_console(&mut command);
    let child = command.spawn().map_err(|e| format!("impossible de lancer le serveur : {}", e))?;
    lifecycle::bind_to_app(&child);
    Ok(child)
}

fn start_tunnel(resources: &Path, port: u16, settings: &Settings) -> Result<Option<Child>, String> {
    if settings.share_mode != "cloudflare" || settings.public_url.is_empty() {
        return Ok(None);
    }
    let token = match secret::load_tunnel_token()? {
        Some(token) => token,
        None => return Ok(None),
    };
    let binary = resources.join(exe_name("cloudflared"));
    if !binary.exists() {
        return Err("cloudflared est absent de cette installation".to_string());
    }
    let mut command = Command::new(binary);
    command
        .arg("tunnel")
        .arg("--no-autoupdate")
        .arg("--url")
        .arg(format!("http://127.0.0.1:{}", port))
        .arg("run")
        .env("TUNNEL_TOKEN", token.trim())
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null());
    hide_console(&mut command);
    let child = command.spawn().map_err(|e| format!("impossible de lancer le tunnel : {}", e))?;
    lifecycle::bind_to_app(&child);
    Ok(Some(child))
}

fn wait_until_ready(port: u16, child: &mut Child) -> Result<(), String> {
    let address = SocketAddr::from(([127, 0, 0, 1], port));
    let deadline = Instant::now() + Duration::from_secs(90);
    while Instant::now() < deadline {
        if let Ok(Some(status)) = child.try_wait() {
            return Err(format!("le serveur s'est arrêté ({})", status));
        }
        if let Ok(mut stream) = TcpStream::connect_timeout(&address, Duration::from_millis(500)) {
            let _ = stream.set_read_timeout(Some(Duration::from_secs(2)));
            let request = "GET /api/me HTTP/1.0\r\nHost: 127.0.0.1\r\n\r\n";
            if stream.write_all(request.as_bytes()).is_ok() {
                let mut buffer = [0u8; 16];
                if stream.read(&mut buffer).unwrap_or(0) > 0 {
                    return Ok(());
                }
            }
        }
        thread::sleep(Duration::from_millis(300));
    }
    Err("le serveur n'a pas démarré à temps".to_string())
}

fn stop_processes(app: &AppHandle) {
    if let Some(state) = app.try_state::<Shared>() {
        if let Ok(mut runtime) = state.0.lock() {
            runtime.generation += 1;
            if let Some(path) = runtime.funnel.take() {
                tailscale::reset_funnel(&path);
            }
            for child in [runtime.tunnel.take(), runtime.server.take()].into_iter().flatten() {
                let mut child = child;
                let _ = child.kill();
                let _ = child.wait();
            }
        }
    }
}

fn show_error(app: &AppHandle, message: &str) {
    if let Some(window) = app.get_webview_window("main") {
        let text = format!("Arbora n'a pas pu démarrer : {}", message);
        let _ = window.eval(&format!(
            "document.body.textContent = {:?}; document.body.style.padding = '32px'",
            text
        ));
    }
}

fn current_generation(app: &AppHandle) -> Option<u64> {
    let state = app.try_state::<Shared>()?;
    let runtime = state.0.lock().ok()?;
    Some(runtime.generation)
}

fn launch(app: AppHandle) {
    thread::spawn(move || {
        stop_processes(&app);
        let generation = match current_generation(&app) {
            Some(g) => g,
            None => return,
        };
        let (resources, data) = match (resources_dir(&app), data_dir(&app)) {
            (Ok(r), Ok(d)) => (r, d),
            (Err(e), _) | (_, Err(e)) => return show_error(&app, &e),
        };
        let migration = migrate_legacy_token(&data);
        let mut settings = read_settings(&data);
        let mut message = migration.err().unwrap_or_default();
        let mut funnel_binary: Option<PathBuf> = None;
        match settings.share_mode.as_str() {
            "tailscale" => match tailscale::binary() {
                None => message = "Tailscale n'est pas installé sur cet ordinateur.".to_string(),
                Some(path) => match tailscale::dns_name(&path) {
                    Ok(name) => {
                        settings.public_url = format!("https://{}", name);
                        funnel_binary = Some(path);
                    }
                    Err(reason) => message = reason,
                },
            },
            "cloudflare" => {}
            _ => settings.public_url = String::new(),
        }
        let port = pick_port();
        let mut server = match start_server(&resources, &data, port, &settings) {
            Ok(child) => child,
            Err(message) => return show_error(&app, &message),
        };
        let ready = wait_until_ready(port, &mut server);
        let mut active_funnel: Option<PathBuf> = None;
        if ready.is_ok() {
            if let Some(path) = funnel_binary {
                match tailscale::start_funnel(&path, port) {
                    Ok(()) => {
                        active_funnel = Some(path);
                        message = format!("Partage actif : {}", settings.public_url);
                    }
                    Err(reason) => message = reason,
                }
            } else if settings.share_mode == "cloudflare" && !settings.public_url.is_empty() {
                message = format!("Tunnel Cloudflare actif : {}", settings.public_url);
            }
        }
        let tunnel = if ready.is_ok() {
            match start_tunnel(&resources, port, &settings) {
                Ok(child) => child,
                Err(message) => {
                    show_error(&app, &message);
                    None
                }
            }
        } else {
            None
        };
        let state = match app.try_state::<Shared>() {
            Some(state) => state,
            None => return,
        };
        let mut runtime = match state.0.lock() {
            Ok(guard) => guard,
            Err(_) => return,
        };
        if runtime.generation != generation {
            let _ = server.kill();
            if let Some(mut t) = tunnel {
                let _ = t.kill();
            }
            return;
        }
        runtime.server = Some(server);
        runtime.tunnel = tunnel;
        runtime.funnel = active_funnel;
        runtime.public_url = settings.public_url.clone();
        runtime.message = message;
        drop(runtime);
        match ready {
            Ok(()) => {
                if let Some(window) = app.get_webview_window("main") {
                    if let Ok(url) = format!("http://localhost:{}", port).parse() {
                        let _ = window.navigate(url);
                    }
                }
            }
            Err(message) => {
                stop_processes(&app);
                show_error(&app, &message);
            }
        }
    });
}

#[tauri::command]
fn get_settings(app: AppHandle) -> Result<SettingsView, String> {
    let settings = read_settings(&data_dir(&app)?);
    let stored = secret::load_tunnel_token().ok().flatten().is_some() || !settings.tunnel_token.trim().is_empty();
    Ok(SettingsView {
        share_mode: settings.share_mode,
        public_url: settings.public_url,
        tunnel_token_set: stored,
        google_client_id: settings.google_client_id,
        registration_open: settings.registration_open,
    })
}

#[tauri::command]
fn save_settings(app: AppHandle, settings: Settings) -> Result<(), String> {
    let share_mode = match settings.share_mode.as_str() {
        "cloudflare" | "tailscale" => settings.share_mode.clone(),
        _ => "none".to_string(),
    };
    let google_client_id = settings.google_client_id.trim().to_string();
    if !google_client_id.is_empty() && !valid_google_client_id(&google_client_id) {
        return Err("L'identifiant client Google doit se terminer par .apps.googleusercontent.com".to_string());
    }
    let cleaned = Settings {
        share_mode,
        public_url: normalize_public_url(&settings.public_url)?,
        tunnel_token: String::new(),
        google_client_id,
        registration_open: settings.registration_open,
    };
    let new_token = settings.tunnel_token.trim();
    if !new_token.is_empty() {
        secret::store_tunnel_token(new_token)?;
    }
    write_settings(&data_dir(&app)?, &cleaned)?;
    if !cfg!(debug_assertions) {
        launch(app);
    }
    Ok(())
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct Status {
    public_url: String,
    message: String,
    tailscale_installed: bool,
}

#[tauri::command]
fn get_status(state: State<Shared>) -> Status {
    let (public_url, message) = state
        .0
        .lock()
        .map(|r| (r.public_url.clone(), r.message.clone()))
        .unwrap_or_default();
    Status { public_url, message, tailscale_installed: tailscale::binary().is_some() }
}

#[tauri::command]
fn open_link(url: String) -> Result<(), String> {
    let allowed = url == tailscale::DOWNLOAD_URL
        || url == GOOGLE_CONSOLE_URL
        || url.starts_with("https://login.tailscale.com/");
    if !allowed || url.contains(char::is_whitespace) {
        return Err("lien non autorisé".to_string());
    }
    let mut command = if cfg!(windows) {
        let mut c = Command::new("rundll32");
        c.arg("url.dll,FileProtocolHandler").arg(&url);
        c
    } else if cfg!(target_os = "macos") {
        let mut c = Command::new("open");
        c.arg(&url);
        c
    } else {
        let mut c = Command::new("xdg-open");
        c.arg(&url);
        c
    };
    hide_console(&mut command);
    command.spawn().map(|_| ()).map_err(|e| e.to_string())
}

fn open_settings(app: &AppHandle) {
    if let Some(window) = app.get_webview_window("settings") {
        let _ = window.set_focus();
        return;
    }
    let _ = WebviewWindowBuilder::new(app, "settings", WebviewUrl::App("settings.html".into()))
        .title("Paramètres du serveur")
        .inner_size(560.0, 720.0)
        .build();
}

pub fn run() {
    tauri::Builder::default()
        .manage(Shared(Mutex::new(Runtime::default())))
        .invoke_handler(tauri::generate_handler![get_settings, save_settings, get_status, open_link])
        .setup(|app| {
            let item = MenuItemBuilder::with_id("settings", "Paramètres du serveur…")
                .accelerator("CmdOrCtrl+,")
                .build(app)?;
            let settings_menu = SubmenuBuilder::new(app, "Paramètres").item(&item).build()?;
            let app_menu = SubmenuBuilder::new(app, "Arbora Serveur").quit().build()?;
            app.set_menu(MenuBuilder::new(app).item(&app_menu).item(&settings_menu).build()?)?;
            app.on_menu_event(|app, event| {
                if event.id() == "settings" {
                    open_settings(app);
                }
            });

            if cfg!(debug_assertions) {
                if let (Some(window), Some(dev)) =
                    (app.get_webview_window("main"), app.config().build.dev_url.clone())
                {
                    window.navigate(dev)?;
                }
                return Ok(());
            }
            launch(app.handle().clone());
            Ok(())
        })
        .build(tauri::generate_context!())
        .expect("erreur au lancement de l'application Arbora")
        .run(|app, event| {
            if let RunEvent::Exit = event {
                stop_processes(app);
            }
        });
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn google_client_id_format() {
        assert!(valid_google_client_id("123456789012-abcdefghijklmnop.apps.googleusercontent.com"));
        assert!(!valid_google_client_id("abc"));
        assert!(!valid_google_client_id("123456789012-abcdefghijklmnop.example.com"));
        assert!(!valid_google_client_id("1234 56789012-abcdefghijklmnop.apps.googleusercontent.com"));
    }

    #[test]
    fn tunnel_token_is_never_serialized() {
        let settings = Settings { tunnel_token: "secret".to_string(), ..Settings::default() };
        let text = serde_json::to_string(&settings).unwrap();
        assert!(!text.contains("secret"));
        assert!(!text.contains("tunnelToken"));
    }

    #[test]
    fn legacy_token_is_still_read() {
        let settings: Settings = serde_json::from_str(r#"{"tunnelToken":"ancien"}"#).unwrap();
        assert_eq!(settings.tunnel_token, "ancien");
    }

    #[test]
    fn trusted_proxy_follows_share_mode() {
        let mut settings = Settings::default();
        assert_eq!(trusted_proxy(&settings), "none");
        settings.share_mode = "cloudflare".to_string();
        assert_eq!(trusted_proxy(&settings), "cloudflare");
        settings.share_mode = "tailscale".to_string();
        assert_eq!(trusted_proxy(&settings), "tailscale");
    }

    #[test]
    fn public_url_must_be_https() {
        assert_eq!(normalize_public_url("https://arbora.example.fr/").unwrap(), "https://arbora.example.fr");
        assert!(normalize_public_url("http://arbora.example.fr").is_err());
        assert_eq!(normalize_public_url("  ").unwrap(), "");
    }
}
