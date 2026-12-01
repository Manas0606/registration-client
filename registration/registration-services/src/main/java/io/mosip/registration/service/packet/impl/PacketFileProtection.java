package io.mosip.registration.service.packet.impl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.DosFileAttributeView;

/**
 * A persistent guard against accidental removal on Windows. The read-only
 * attribute is not an authorization boundary; deployment must separately
 * restrict access to the packet directory at the operating-system level.
 */
final class PacketFileProtection {

	private PacketFileProtection() {
	}

	static void setReadOnly(Path packet, boolean readOnly) throws IOException {
		if (!Files.isRegularFile(packet)) {
			throw new IOException("Packet file is missing: " + packet);
		}
		DosFileAttributeView view = Files.getFileAttributeView(packet, DosFileAttributeView.class);
		if (view != null) {
			view.setReadOnly(readOnly);
		}
	}
}
