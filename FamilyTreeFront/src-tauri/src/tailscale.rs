use std::io::Read;
use std::path::PathBuf;
use std::process::{Command, Stdio};
use std::thread;
use std::time::{Duration, Instant};

pub const DOWNLOAD_URL: &str = "https://tailscale.com/download";

pub fn binary() -> Option<PathBuf> {
    let mut candidates: Vec<PathBuf> = Vec::new();
    if cfg!(windows) {
        candidates.push(PathBuf::from(r"C:\Program Files\Tailscale\tailscale.exe"));
        candidates.push(PathBuf::from(r"C:\Program Files (x86)\Tailscale\tailscale.exe"));
    }
    if cfg!(target_os = "macos") {
        candidates.push(PathBuf::from("/Applications/Tailscale.app/Contents/MacOS/Tailscale"));
    }
    candidates.push(PathBuf::from("tailscale"));
    candidates.into_iter().find(|path| {
        let mut command = Command::new(path);
        command.arg("version").stdin(Stdio::null()).stdout(Stdio::null()).stderr(Stdio::null());
        hide_console(&mut command);
        command.status().map(|status| status.success()).unwrap_or(false)
    })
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

pub fn parse_dns_name(json: &str) -> Result<String, String> {
    let value: serde_json::Value = serde_json::from_str(json).map_err(|_| "réponse Tailscale illisible".to_string())?;
    let state = value.get("BackendState").and_then(|v| v.as_str()).unwrap_or("");
    if state != "Running" {
        return Err(match state {
            "NeedsLogin" | "NoState" | "" => "Tailscale n'est pas connecté : ouvrez Tailscale et connectez-vous.".to_string(),
            "Stopped" => "Tailscale est arrêté : activez-le dans sa barre des tâches.".to_string(),
            other => format!("Tailscale n'est pas prêt (état : {}).", other),
        });
    }
    let name = value
        .get("Self")
        .and_then(|s| s.get("DNSName"))
        .and_then(|v| v.as_str())
        .map(|s| s.trim_end_matches('.').to_string())
        .unwrap_or_default();
    if name.is_empty() {
        return Err("Tailscale n'a pas fourni de nom pour cet ordinateur. Activez MagicDNS et HTTPS dans la console Tailscale.".to_string());
    }
    Ok(name)
}

pub fn parse_enable_url(output: &str) -> Option<String> {
    output
        .split_whitespace()
        .find(|word| word.starts_with("https://login.tailscale.com/"))
        .map(|word| word.trim_matches(|c: char| c == '"' || c == '\'' || c == ')' || c == '(' || c == ',').to_string())
}

struct Output {
    text: String,
    finished: bool,
    success: bool,
}

fn run(path: &PathBuf, args: &[&str], limit: Duration) -> Result<Output, String> {
    let mut command = Command::new(path);
    command.args(args).stdin(Stdio::null()).stdout(Stdio::piped()).stderr(Stdio::piped());
    hide_console(&mut command);
    let mut child = command.spawn().map_err(|e| format!("Tailscale introuvable : {}", e))?;
    let deadline = Instant::now() + limit;
    let (finished, success) = loop {
        match child.try_wait() {
            Ok(Some(status)) => break (true, status.success()),
            Ok(None) if Instant::now() < deadline => thread::sleep(Duration::from_millis(100)),
            _ => {
                let _ = child.kill();
                let _ = child.wait();
                break (false, false);
            }
        }
    };
    let mut text = String::new();
    if let Some(mut out) = child.stdout.take() {
        let _ = out.read_to_string(&mut text);
    }
    if let Some(mut err) = child.stderr.take() {
        let _ = err.read_to_string(&mut text);
    }
    Ok(Output { text, finished, success })
}

pub fn dns_name(path: &PathBuf) -> Result<String, String> {
    let output = run(path, &["status", "--json"], Duration::from_secs(10))?;
    parse_dns_name(&output.text)
}

pub fn start_funnel(path: &PathBuf, port: u16) -> Result<(), String> {
    let target = format!("http://127.0.0.1:{}", port);
    let output = run(path, &["funnel", "--bg", &target], Duration::from_secs(20))?;
    if output.finished && output.success {
        return Ok(());
    }
    match parse_enable_url(&output.text) {
        Some(url) => Err(format!(
            "Funnel n'est pas encore autorisé sur votre compte Tailscale. Ouvrez : {}",
            url
        )),
        None => Err(format!("Tailscale Funnel n'a pas démarré : {}", output.text.trim())),
    }
}

pub fn reset_funnel(path: &PathBuf) {
    let _ = run(path, &["funnel", "reset"], Duration::from_secs(10));
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn dns_name_is_read_from_running_status() {
        let json = r#"{"BackendState":"Running","Self":{"DNSName":"portable.tail1234.ts.net."}}"#;
        assert_eq!(parse_dns_name(json).unwrap(), "portable.tail1234.ts.net");
    }

    #[test]
    fn needs_login_is_reported() {
        let json = r#"{"BackendState":"NeedsLogin"}"#;
        assert!(parse_dns_name(json).unwrap_err().contains("connect"));
    }

    #[test]
    fn stopped_is_reported() {
        let json = r#"{"BackendState":"Stopped"}"#;
        assert!(parse_dns_name(json).unwrap_err().contains("arrêté"));
    }

    #[test]
    fn missing_name_is_reported() {
        let json = r#"{"BackendState":"Running","Self":{}}"#;
        assert!(parse_dns_name(json).unwrap_err().contains("MagicDNS"));
    }

    #[test]
    fn garbage_is_rejected() {
        assert!(parse_dns_name("pas du json").is_err());
    }

    #[test]
    fn enable_url_is_extracted() {
        let text = "Funnel is not enabled on your tailnet.\nTo enable, visit:\n\n\thttps://login.tailscale.com/f/funnel?node=abc123\n";
        assert_eq!(parse_enable_url(text).unwrap(), "https://login.tailscale.com/f/funnel?node=abc123");
    }

    #[test]
    fn foreign_urls_are_ignored() {
        assert!(parse_enable_url("visit https://evil.example/f/funnel").is_none());
    }
}
