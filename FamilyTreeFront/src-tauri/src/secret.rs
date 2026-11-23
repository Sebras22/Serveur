const SERVICE: &str = "app.arbora.server";
const ACCOUNT: &str = "tunnel-token";

fn entry(service: &str) -> Result<keyring::Entry, String> {
    keyring::Entry::new(service, ACCOUNT).map_err(|e| format!("coffre du système indisponible : {}", e))
}

fn load(service: &str) -> Result<Option<String>, String> {
    match entry(service)?.get_password() {
        Ok(token) if token.trim().is_empty() => Ok(None),
        Ok(token) => Ok(Some(token)),
        Err(keyring::Error::NoEntry) => Ok(None),
        Err(e) => Err(format!("lecture du jeton impossible : {}", e)),
    }
}

fn store(service: &str, token: &str) -> Result<(), String> {
    entry(service)?
        .set_password(token)
        .map_err(|e| format!("enregistrement du jeton impossible dans le coffre du système : {}", e))
}

pub fn load_tunnel_token() -> Result<Option<String>, String> {
    load(SERVICE)
}

pub fn store_tunnel_token(token: &str) -> Result<(), String> {
    store(SERVICE, token)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn token_round_trips_through_the_system_vault() {
        let service = "app.arbora.server.test";
        assert_eq!(load(service).unwrap(), None);
        store(service, "jeton-de-test").unwrap();
        assert_eq!(load(service).unwrap(), Some("jeton-de-test".to_string()));
        entry(service).unwrap().delete_credential().unwrap();
        assert_eq!(load(service).unwrap(), None);
    }
}
