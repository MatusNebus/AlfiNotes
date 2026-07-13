# Security

AlfiNotes is designed for a private personal-assistant setup.

## Defaults

- Keep the FastAPI backend bound to `127.0.0.1` unless you intentionally put it behind a private VPN/tunnel.
- Use a long random bearer token in `ALFINOTES_TOKEN`.
- Do not commit real server URLs, tokens, APKs, keystores, `.env` files, or Android `local.properties`.
- The backend has no delete endpoints; it writes append-only Markdown by default.

## If exposing outside localhost

Use HTTPS, rate limiting, logging, firewall rules, and preferably VPN/Tailscale/WireGuard instead of a raw public port.
