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

The lock is a Windows NTFS deletion safeguard, not a security boundary: the
file owner can change its ACL. On other filesystems the ACL is not applied.
If recovery cannot update one file, it logs the error and continues startup.

## Upgrade note

At startup, existing ZIPs without a confirmed upload are protected. The
client must be run from the configured packet store on an NTFS volume. Verify
that the packet store and database refer to the same client installation.
