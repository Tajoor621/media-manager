# Release decisions

## A1 · Rotation
The owner must revoke the exposed preview credential with the issuer now, review access logs and issue a separate client per deployment. Removing the literal leaves it in Git history. Prefer issuer revocation over relying on history rewriting. The static Pages export has no auth server.

## A16 · Vendor integration
Owner instruction applied. The default build excludes vendor head injection. Set ENABLE_VENDOR_PWA=1 at build and server runtime only for an intentional vendor deployment.
