package io.mosip.registration.service.packet.impl;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclFileAttributeView;
import java.util.List;

import org.junit.Assume;
import org.junit.Test;

import io.mosip.registration.constants.RegistrationClientStatusCode;
import io.mosip.registration.entity.Registration;
import io.mosip.registration.repositories.RegistrationRepository;

public class PacketProtectionRecoveryTest {

	@Test
	public void restartProtectsPendingPacketAndReleasesUploadedPacket() throws Exception {
		Path root = Files.createTempDirectory("packet-recovery-test");
		Path directory = Files.createDirectory(root.resolve("account"));
		Path pending = directory.resolve("pending.zip");
		Path uploaded = directory.resolve("uploaded.zip");
		AclFileAttributeView directoryView = Files.getFileAttributeView(directory, AclFileAttributeView.class);
		List<AclEntry> originalAcl = directoryView == null ? null : directoryView.getAcl();
		try {
			Assume.assumeTrue(PacketFileProtection.isSupported()
					&& "NTFS".equalsIgnoreCase(Files.getFileStore(directory).type()));
			Files.write(pending, new byte[] { 1 });
			Files.write(uploaded, new byte[] { 2 });
			Registration registration = new Registration();
			registration.setClientStatusCode(RegistrationClientStatusCode.UPLOADED_SUCCESSFULLY.getCode());
			registration.setFileUploadStatus(RegistrationClientStatusCode.UPLOAD_SUCCESS_STATUS.getCode());
			RegistrationRepository repository = mock(RegistrationRepository.class);
			when(repository.findByPacketId("uploaded")).thenReturn(registration);

			new PacketProtectionRecovery(repository, root.toString(), "account").reconcile();

			try {
				Files.delete(pending);
				fail("Pending packet was deleted after restart");
			} catch (IOException expected) {
				assertTrue(Files.exists(pending));
			}
			Files.delete(uploaded);
		} finally {
			if (Files.exists(pending)) {
				PacketFileProtection.setProtected(pending, false);
				Files.delete(pending);
			}
			if (Files.exists(uploaded)) Files.delete(uploaded);
			if (originalAcl != null) directoryView.setAcl(originalAcl);
			Files.delete(directory);
			Files.delete(root);
		}
	}
}
