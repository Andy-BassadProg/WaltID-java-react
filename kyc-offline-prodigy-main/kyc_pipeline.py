#!/usr/bin/env python3
"""
Pipeline KYC automatisé pour waltid-identity.

Automatise : login wallet -> onboarding issuer (une fois, mis en cache) ->
émission d'un credential depuis un JSON de données -> réception dans le wallet ->
génération d'une demande de vérification -> présentation -> lecture du résultat.

Usage :
    python3 kyc_pipeline.py issue --data data/jean_dupont.json
    python3 kyc_pipeline.py verify --credential-id urn:uuid:XXXX
    python3 kyc_pipeline.py full --data data/jean_dupont.json

Config (config.json, à créer une fois - voir config.example.json) :
    - wallet_base_url, issuer_base_url, verifier_base_url
    - wallet_email, wallet_password
    - wallet_id, did  (si connus à l'avance ; sinon récupérés automatiquement après login)

Etat persistant (state/) :
    - state/cookies.txt        cookies de session wallet
    - state/issuer.json        clé + DID de l'émetteur (onboardé une seule fois)
    - state/last_credential.json  dernier credential émis (id, etc.)
"""

import argparse
import json
import subprocess
import sys
import uuid
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent
STATE_DIR = BASE_DIR / "state"
STATE_DIR.mkdir(exist_ok=True)

CONFIG_PATH = BASE_DIR / "config.json"
COOKIES_PATH = STATE_DIR / "cookies.txt"
ISSUER_PATH = STATE_DIR / "issuer.json"
LAST_CREDENTIAL_PATH = STATE_DIR / "last_credential.json"


def load_config():
    if not CONFIG_PATH.exists():
        sys.exit(
            f"Fichier de config manquant : {CONFIG_PATH}\n"
            f"Copiez config.example.json vers config.json et remplissez vos valeurs."
        )
    with open(CONFIG_PATH) as f:
        return json.load(f)


def run_curl(args, capture_json=True):
    """Exécute curl et retourne (stdout_text, parsed_json_or_None)."""
    result = subprocess.run(["curl", "-s"] + args, capture_output=True, text=True)
    text = result.stdout.strip()
    parsed = None
    if capture_json and text:
        try:
            parsed = json.loads(text)
        except json.JSONDecodeError:
            parsed = None
    return text, parsed


def ensure_demo_account(config):
    """Cree le compte demo s'il n'existe pas encore (tolerant si deja present)."""
    wallet_base = config["wallet_base_url"]
    text, parsed = run_curl(
        [
            "-X", "POST", f"{wallet_base}/wallet-api/auth/register",
            "-H", "Content-Type: application/json",
            "-d", json.dumps({
                "type": "email",
                "name": "demo",
                "email": config["wallet_email"],
                "password": config["wallet_password"],
            }),
        ]
    )
    if text and "Registration succeeded" in text:
        print("  Compte demo cree.")
    else:
        print("  Compte demo deja existant.")


def ensure_login(config):
    """Se connecte si aucun cookie valide n'existe, retourne wallet_id et did."""
    ensure_demo_account(config)
    wallet_base = config["wallet_base_url"]

    needs_login = True
    if COOKIES_PATH.exists():
        text, parsed = run_curl(
            ["-b", str(COOKIES_PATH), f"{wallet_base}/wallet-api/wallet/accounts/wallets"]
        )
        if parsed is not None and isinstance(parsed, dict) and "wallets" in parsed:
            needs_login = False

    if needs_login:
        print("→ Connexion au wallet...")
        text, parsed = run_curl(
            [
                "-c", str(COOKIES_PATH),
                "-X", "POST", f"{wallet_base}/wallet-api/auth/login",
                "-H", "Content-Type: application/json",
                "-d", json.dumps({
                    "type": "email",
                    "email": config["wallet_email"],
                    "password": config["wallet_password"],
                }),
            ]
        )
        if parsed is None or "token" not in parsed:
            sys.exit(f"Échec du login : {text}")
        print("  Connecté avec succès.")

    wallet_id = config.get("wallet_id")
    did = config.get("did")

    if not wallet_id:
        text, parsed = run_curl(
            ["-b", str(COOKIES_PATH), f"{wallet_base}/wallet-api/wallet/accounts/wallets"]
        )
        if not parsed or not parsed.get("wallets"):
            sys.exit(f"Impossible de récupérer le wallet_id : {text}")
        wallet_id = parsed["wallets"][0]["id"]
        print(f"  wallet_id détecté : {wallet_id}")

    if not did:
        text, parsed = run_curl(
            ["-b", str(COOKIES_PATH), f"{wallet_base}/wallet-api/wallet/{wallet_id}/dids"]
        )
        if not parsed or not isinstance(parsed, list) or len(parsed) == 0:
            sys.exit(f"Impossible de récupérer le DID : {text}")
        did = parsed[0]["did"]
        print(f"  did détecté : {did}")

    return wallet_id, did


def ensure_issuer(config):
    """Onboarde un issuer une seule fois, réutilise ensuite le résultat en cache."""
    if ISSUER_PATH.exists():
        with open(ISSUER_PATH) as f:
            return json.load(f)

    print("→ Onboarding d'un nouvel issuer...")
    issuer_base = config["issuer_base_url"]
    text, parsed = run_curl(
        [
            "-X", "POST", f"{issuer_base}/onboard/issuer",
            "-H", "Content-Type: application/json",
            "-d", json.dumps({
                "key": {"backend": "jwk", "keyType": "secp256r1"},
                "did": {"method": "key"},
            }),
        ]
    )
    if not parsed or "issuerDid" not in parsed:
        sys.exit(f"Échec de l'onboarding issuer : {text}")

    with open(ISSUER_PATH, "w") as f:
        json.dump(parsed, f, indent=2)
    print(f"  issuer_did : {parsed['issuerDid']}")
    return parsed


def issue_credential(config, data_path):
    """Émet un credential à partir d'un fichier JSON de données métier, l'envoie au wallet."""
    wallet_id, did = ensure_login(config)
    issuer = ensure_issuer(config)

    with open(data_path) as f:
        credential_subject = json.load(f)

    credential_id = f"urn:uuid:{uuid.uuid4()}"

    issuance_request = {
        "issuerKey": issuer["issuerKey"],
        "issuerDid": issuer["issuerDid"],
        "credentialConfigurationId": config.get(
            "credential_configuration_id", "IdentityCredential_jwt_vc_json"
        ),
        "credentialData": {
            "@context": ["https://www.w3.org/2018/credentials/v1"],
            "type": ["VerifiableCredential", "IdentityCredential"],
            "id": credential_id,
            "issuer": {"id": issuer["issuerDid"]},
            "credentialSubject": credential_subject,
        },
        "mapping": {
            "id": "<uuid>",
            "issuer": {"id": "<issuerDid>"},
        },
    }

    req_path = STATE_DIR / "issuance_request.json"
    with open(req_path, "w") as f:
        json.dump(issuance_request, f, indent=2)

    print("→ Émission du credential...")
    issuer_base = config["issuer_base_url"]
    text, _ = run_curl(
        [
            "-X", "POST", f"{issuer_base}/openid4vc/jwt/issue",
            "-H", "Content-Type: application/json",
            "-d", f"@{req_path}",
        ],
        capture_json=False,
    )
    raw_offer = text.strip()
    if not raw_offer.startswith("openid-credential-offer://"):
        sys.exit(f"Échec de l'émission (réponse inattendue) : {raw_offer}")

    print("→ Réception du credential dans le wallet...")
    wallet_base = config["wallet_base_url"]
    text, parsed = run_curl(
        [
            "-b", str(COOKIES_PATH),
            "-X", "POST",
            f"{wallet_base}/wallet-api/wallet/{wallet_id}/exchange/useOfferRequest?did={did}",
            "-H", "Content-Type: text/plain",
            "--data-raw", raw_offer,
        ]
    )
    if not parsed or not isinstance(parsed, list):
        sys.exit(f"Échec de la réception dans le wallet : {text}")

    # IMPORTANT : le placeholder mapping.id="<uuid>" fait que l'issuer-api génère
    # son propre UUID final pour le credential, différent de celui qu'on a généré
    # côté client. On récupère donc le VRAI id depuis la réponse du wallet.
    real_credential_id = parsed[0]["id"]
    if real_credential_id != credential_id:
        print(f"  (id réel attribué par le serveur : {real_credential_id})")

    with open(LAST_CREDENTIAL_PATH, "w") as f:
        json.dump({"credential_id": real_credential_id, "wallet_id": wallet_id, "did": did}, f, indent=2)

    print(f"✓ Credential émis et stocké avec succès : {real_credential_id}")
    return real_credential_id


def verify_credential(config, credential_id):
    """Génère une demande de vérification, la présente, et affiche le résultat."""
    wallet_id, did = ensure_login(config)
    verifier_base = config["verifier_base_url"]
    wallet_base = config["wallet_base_url"]

    print("→ Génération de la demande de vérification...")
    text, _ = run_curl(
        [
            "-X", "POST", f"{verifier_base}/openid4vc/verify",
            "-H", "Content-Type: application/json",
            "-d", json.dumps({
                "request_credentials": [
                    {"format": "jwt_vc_json", "type": config.get("credential_type", "IdentityCredential")}
                ]
            }),
        ],
        capture_json=False,
    )
    raw_verify_offer = text.strip()
    if not raw_verify_offer.startswith("openid4vp://"):
        sys.exit(f"Échec de la génération de la demande de vérification : {raw_verify_offer}")

    state = raw_verify_offer.split("state=")[1].split("&")[0]
    print(f"  state : {state}")

    print("→ Envoi de la présentation depuis le wallet...")
    present_body = {
        "presentationRequest": raw_verify_offer,
        "selectedCredentials": [credential_id],
    }
    present_path = STATE_DIR / "present_request.json"
    with open(present_path, "w") as f:
        json.dump(present_body, f, indent=2)

    text, parsed = run_curl(
        [
            "-b", str(COOKIES_PATH),
            "-X", "POST",
            f"{wallet_base}/wallet-api/wallet/{wallet_id}/exchange/usePresentationRequest?did={did}",
            "-H", "Content-Type: application/json",
            "-d", f"@{present_path}",
        ]
    )
    if parsed is None:
        sys.exit(f"Échec de la présentation : {text}")

    print("→ Lecture du résultat de vérification...")
    text, parsed = run_curl([f"{verifier_base}/openid4vc/session/{state}"])
    if not parsed:
        sys.exit(f"Impossible de lire le résultat de session : {text}")

    result = parsed.get("verificationResult")
    subject = None
    policy_results = parsed.get("policyResults", {}).get("results", [])
    for entry in policy_results:
        if entry.get("credential") == "IdentityCredential":
            for policy in entry.get("policyResults", []):
                subject = policy.get("result", {}).get("vc", {}).get("credentialSubject")

    print(f"\n{'='*50}")
    print(f"Résultat de vérification : {'✓ VALIDE' if result else '✗ INVALIDE'}")
    if subject:
        print("Données du credential vérifiées :")
        for k, v in subject.items():
            print(f"  - {k}: {v}")
    if not result:
        print("Détail (aucun tokenResponse reçu = présentation non arrivée au verifier) :")
        print(json.dumps(parsed, indent=2)[:1500])
    print(f"{'='*50}\n")

    return result


def main():
    parser = argparse.ArgumentParser(description="Pipeline KYC automatisé waltid-identity")
    subparsers = parser.add_subparsers(dest="command", required=True)

    p_issue = subparsers.add_parser("issue", help="Émettre un credential")
    p_issue.add_argument("--data", required=True, help="Fichier JSON des données du credential")

    p_verify = subparsers.add_parser("verify", help="Vérifier un credential")
    p_verify.add_argument(
        "--credential-id",
        help="ID du credential à présenter (par défaut : dernier émis)",
    )

    p_full = subparsers.add_parser("full", help="Émission + vérification en une fois")
    p_full.add_argument("--data", required=True, help="Fichier JSON des données du credential")

    args = parser.parse_args()
    config = load_config()

    if args.command == "issue":
        issue_credential(config, args.data)

    elif args.command == "verify":
        credential_id = args.credential_id
        if not credential_id:
            if not LAST_CREDENTIAL_PATH.exists():
                sys.exit("Aucun --credential-id fourni et aucun credential précédent en cache.")
            with open(LAST_CREDENTIAL_PATH) as f:
                credential_id = json.load(f)["credential_id"]
            print(f"→ Utilisation du dernier credential émis : {credential_id}")
        verify_credential(config, credential_id)

    elif args.command == "full":
        credential_id = issue_credential(config, args.data)
        verify_credential(config, credential_id)


if __name__ == "__main__":
    main()
