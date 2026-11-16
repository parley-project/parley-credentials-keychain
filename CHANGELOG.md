# Changelog

## parley-credentials-keychain 2.0.0 (unreleased)

### Added (2026-11-16: keychain entries can be listed)

- **`list()` gives the keychain entries Parley knows** (`KeychainIndex`): a keychain can't be
  listed, so the names (never the secrets) of the entries stored through Parley, and of entries
  another tool stored once they have been read by name, are kept in Java preferences. They show in
  fsh's `cred list` and in a connection dialog's "From store..." (which said "No stored secrets to
  list" for a password saved with "Save to keychain"). `list(request)` puts the request's factory's
  own entries (`parley/sftp/...`) first. A name is dropped when the entry is removed through Parley,
  or when reading it finds it gone.
- `KeychainCredentialProvider(KeychainStore, KeychainIndex)`; the one-argument constructor keeps no
  index and lists nothing, as before.

## parley-credentials-keychain 1.0.0 (2026-10-18)

First release.

- `KeychainCredentialProvider`: the `@keychain:service/account` credential provider for parley-files,
  on the macOS Keychain, the Linux Secret Service and the Windows Credential Manager, through
  java-keyring 1.0.4. Registered for `ServiceLoader`.
- Stores and removes entries (`cred set`, `cred rm` in fsh); can't list them.
- Reports itself unavailable, with the reason, where no keychain can be reached.
