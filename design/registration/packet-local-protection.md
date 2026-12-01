# Local packet protection

The registration client now keeps a packet and its registration record until
the local upload has succeeded (`CLIENT_STATUS_CODE=PUSHED` and
`FILE_UPLOAD_STATUS=S`). The deletion job also keeps the record if the packet
cannot be removed. On Windows NTFS, completed packet ZIPs receive a file ACL
that denies deletion, and the packet directory denies `DELETE_CHILD` so its
permissions cannot bypass the file ACL. A read-only attribute is also set.
These settings persist while the client is stopped. Once upload success is
committed, the client removes its file ACL entry and read-only attribute so
the completed packet can be removed manually or by the deletion job. On
startup, the client reconciles existing ZIPs against recorded upload status.

## Required deployment boundary

The client-managed ACL blocks normal deletion, including a force delete, but
the file owner or an administrator can change that ACL and then delete the
packet. It is therefore **not** a security boundary against the OS account
running the desktop client. On Linux this Windows ACL feature is not applied.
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

At startup, existing ZIPs without a confirmed upload are protected. The
client must be run from the configured packet store on an NTFS volume. Verify
that the packet store and database refer to the same client installation.
