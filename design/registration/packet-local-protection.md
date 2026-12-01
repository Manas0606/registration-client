# Local packet protection

The registration client now keeps a packet and its registration record until
the local upload has succeeded (`CLIENT_STATUS_CODE=PUSHED` and
`FILE_UPLOAD_STATUS=S`). The deletion job also keeps the record if the packet
cannot be removed. On Windows, newly created packet ZIPs receive the DOS
read-only attribute. Once the upload response is recorded successfully, the
client clears that attribute so the completed packet can be removed manually
or by the deletion job. The attribute persists while the client is stopped and
helps prevent accidental deletion in File Explorer before upload.

## Required deployment boundary

The read-only attribute is **not** access control. A user who can change that
attribute, an administrator, or a user who can write to the packet directory
can still remove a packet while the client is stopped. On Linux, read-only
file permissions do not prevent deletion from a writable parent directory.
No Java lock held by the client can protect files after the process exits.

To enforce protection against ordinary workstation users, run packet creation,
upload, and deletion under a dedicated operating-system identity. Give that
identity and system administrators access to the packet store
(`object.store.base.location` / `packet.manager.account.name`), and remove
write and delete permissions for interactive user identities on the store and
its parent directory. On Windows use NTFS ACLs; on Linux use ownership and
directory permissions or ACLs. Keep the store on a filesystem that enforces
these permissions. Operators should interact through the client only, without
credentials for the packet-owning identity.

If the desktop client must run under the same OS account as the operator, a
separate privileged local service is needed: it should own the packet store,
accept packet creation/upload requests over a restricted local API, and allow
deletion only after the server confirms upload. The current desktop process
cannot enforce that boundary against someone controlling its OS account.

## Upgrade note

Existing packet ZIPs are not retroactively marked read-only. Apply the
directory ACL before deployment and inventory existing unuploaded packets.
