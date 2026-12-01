package io.mosip.registration.service.packet.impl;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.DosFileAttributeView;
import java.util.List;

import org.junit.Assume;
import org.junit.Test;

public class PacketFileProtectionTest {

	@Test
	public void packetAclSurvivesDeletionAttemptUntilUnlocked() throws Exception {
		Path directory = Files.createTempDirectory("protected-packet-test");
		Path packet = directory.resolve("packet.zip");
		AclFileAttributeView directoryView = Files.getFileAttributeView(directory, AclFileAttributeView.class);
		List<AclEntry> originalDirectoryAcl = directoryView == null ? null : directoryView.getAcl();
		try {
			Assume.assumeTrue(PacketFileProtection.isSupported()
					&& "NTFS".equalsIgnoreCase(Files.getFileStore(directory).type()));
			Files.write(packet, new byte[] { 1 });
			PacketFileProtection.setProtected(packet, true);
			assertTrue(Files.getFileAttributeView(packet, DosFileAttributeView.class).readAttributes().isReadOnly());
			try {
				Files.delete(packet);
				fail("A protected packet was deleted");
			} catch (IOException expected) {
				assertTrue(Files.exists(packet));
			}
			String escapedPath = packet.toString().replace("'", "''");
			Process forceDelete = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive",
					"-Command", "Remove-Item -LiteralPath '" + escapedPath
							+ "' -Force -ErrorAction Stop").start();
			assertTrue("Force deletion unexpectedly succeeded", forceDelete.waitFor() != 0);
			assertTrue(Files.exists(packet));
			PacketFileProtection.setProtected(packet, false);
			Files.delete(packet);
		} finally {
			if (Files.exists(packet)) {
				PacketFileProtection.setProtected(packet, false);
				Files.delete(packet);
			}
			if (originalDirectoryAcl != null) directoryView.setAcl(originalDirectoryAcl);
			Files.delete(directory);
		}
	}
}
