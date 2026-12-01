package io.mosip.registration.service.packet.impl;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.DosFileAttributeView;

import org.junit.Assume;
import org.junit.Test;

public class PacketFileProtectionTest {

	@Test
	public void readOnlyPacketSurvivesDeletionAttemptUntilUnlocked() throws IOException {
		Path packet = Files.createTempFile("protected-packet-test", ".zip");
		try {
			Assume.assumeTrue(Files.getFileAttributeView(packet, DosFileAttributeView.class) != null);
			PacketFileProtection.setReadOnly(packet, true);
			assertTrue(Files.getFileAttributeView(packet, DosFileAttributeView.class).readAttributes().isReadOnly());
			try {
				Files.delete(packet);
				fail("A read-only packet was deleted");
			} catch (IOException expected) {
				assertTrue(Files.exists(packet));
			}
			PacketFileProtection.setReadOnly(packet, false);
			Files.delete(packet);
		} finally {
			if (Files.exists(packet)) {
				PacketFileProtection.setReadOnly(packet, false);
				Files.delete(packet);
			}
		}
	}
}
