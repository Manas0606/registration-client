package io.mosip.registration.service.packet.impl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.DosFileAttributeView;
import java.nio.file.attribute.UserPrincipal;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/**
 * Persistent Windows protection for a completed packet ZIP. A user who can
 * change its ACL can still bypass this; a separate OS identity is required
 * to enforce protection against the packet file's owner.
 */
final class PacketFileProtection {
	private static final EnumSet<AclEntryPermission> FILE_DENIAL =
			EnumSet.of(AclEntryPermission.DELETE, AclEntryPermission.DELETE_CHILD);
	private static final EnumSet<AclEntryPermission> DIRECTORY_DENIAL =
			EnumSet.of(AclEntryPermission.DELETE_CHILD);

	private PacketFileProtection() {
	}

	static boolean isSupported() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
	}

	static synchronized void setProtected(Path packet, boolean protect) throws IOException {
		if (!isSupported()) return;
		if (!Files.isRegularFile(packet, LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("Packet file is missing or not regular: " + packet);
		}
		Path directory = packet.toAbsolutePath().normalize().getParent();
		if (!"NTFS".equalsIgnoreCase(Files.getFileStore(directory).type())) {
			throw new IOException("Packet deletion protection requires NTFS");
		}
		UserPrincipal everyone = everyone(directory);
		AclEntry parentRule = AclEntry.newBuilder().setType(AclEntryType.DENY)
				.setPrincipal(everyone).setPermissions(DIRECTORY_DENIAL).build();
		AclFileAttributeView directoryView = acl(directory);
		List<AclEntry> directoryAcl = new ArrayList<>(directoryView.getAcl());
		if (directoryAcl.isEmpty() || !parentRule.equals(directoryAcl.get(0))) {
			directoryAcl.removeIf(parentRule::equals);
			directoryAcl.add(0, parentRule);
			directoryView.setAcl(directoryAcl);
		}
		List<AclEntry> appliedDirectoryAcl = directoryView.getAcl();
		if (appliedDirectoryAcl.isEmpty() || !parentRule.equals(appliedDirectoryAcl.get(0))) {
			throw new IOException("Packet directory deletion rule was not applied: " + appliedDirectoryAcl);
		}

		AclEntry fileRule = AclEntry.newBuilder().setType(AclEntryType.DENY)
				.setPrincipal(everyone).setPermissions(FILE_DENIAL).build();
		AclFileAttributeView fileView = acl(packet);
		List<AclEntry> fileAcl = new ArrayList<>(fileView.getAcl());
		if (protect && (fileAcl.isEmpty() || !fileRule.equals(fileAcl.get(0)))) {
			fileAcl.removeIf(fileRule::equals);
			fileAcl.add(0, fileRule);
			fileView.setAcl(fileAcl);
		} else if (!protect && fileAcl.removeIf(fileRule::equals)) {
			fileView.setAcl(fileAcl);
		}
		List<AclEntry> appliedFileAcl = fileView.getAcl();
		if (protect ? appliedFileAcl.isEmpty() || !fileRule.equals(appliedFileAcl.get(0))
				: appliedFileAcl.contains(fileRule)) {
			throw new IOException("Packet deletion rule was not applied");
		}
		DosFileAttributeView dos = Files.getFileAttributeView(packet, DosFileAttributeView.class);
		if (dos == null) throw new IOException("DOS file attributes are unavailable");
		dos.setReadOnly(protect);
	}

	private static AclFileAttributeView acl(Path path) throws IOException {
		AclFileAttributeView view = Files.getFileAttributeView(path, AclFileAttributeView.class,
				LinkOption.NOFOLLOW_LINKS);
		if (view == null) throw new IOException("Windows ACLs are unavailable: " + path);
		return view;
	}

	private static UserPrincipal everyone(Path directory) throws IOException {
		try {
			return directory.getFileSystem().getUserPrincipalLookupService()
					.lookupPrincipalByName("Everyone");
		} catch (java.nio.file.attribute.UserPrincipalNotFoundException e) {
			return directory.getFileSystem().getUserPrincipalLookupService()
					.lookupPrincipalByName("S-1-1-0");
		}
	}
}
