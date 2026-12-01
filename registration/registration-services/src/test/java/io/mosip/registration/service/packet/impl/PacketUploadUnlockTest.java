package io.mosip.registration.service.packet.impl;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.DosFileAttributeView;
import java.util.LinkedHashMap;
import java.util.List;

import org.junit.Assume;
import org.junit.Test;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import io.mosip.registration.audit.AuditManagerService;
import io.mosip.registration.constants.RegistrationClientStatusCode;
import io.mosip.registration.constants.RegistrationConstants;
import io.mosip.registration.dao.RegistrationDAO;
import io.mosip.registration.dto.PacketStatusDTO;
import io.mosip.registration.entity.Registration;
import io.mosip.registration.util.restclient.ServiceDelegateUtil;

public class PacketUploadUnlockTest {

	@Test
	public void successfulUploadUnlocksPacket() throws Exception {
		Path directory = Files.createTempDirectory("upload-unlock-test");
		Path packet = directory.resolve("packet.zip");
		AclFileAttributeView directoryView = Files.getFileAttributeView(directory, AclFileAttributeView.class);
		List<AclEntry> originalDirectoryAcl = directoryView == null ? null : directoryView.getAcl();
		try {
			Assume.assumeTrue(PacketFileProtection.isSupported()
					&& "NTFS".equalsIgnoreCase(Files.getFileStore(directory).type()));
			Files.write(packet, new byte[] { 1 });
			PacketFileProtection.setProtected(packet, true);

			PacketStatusDTO dto = new PacketStatusDTO();
			dto.setPacketId("packet");
			dto.setPacketPath(directory.resolve("packet_Ack.html").toString());
			RegistrationDAO dao = mock(RegistrationDAO.class);
			when(dao.updateRegStatus(dto)).thenReturn(new Registration());
			ServiceDelegateUtil delegate = mock(ServiceDelegateUtil.class);
			LinkedHashMap<String, Object> upload = new LinkedHashMap<>();
			upload.put(RegistrationConstants.UPLOAD_STATUS, "SUCCESS");
			LinkedHashMap<String, Object> response = new LinkedHashMap<>();
			response.put(RegistrationConstants.RESPONSE, upload);
			when(delegate.post(anyString(), any(), anyString())).thenReturn(response);
			PacketUploadServiceImpl service = new PacketUploadServiceImpl();
			ReflectionTestUtils.setField(service, "registrationDAO", dao);
			ReflectionTestUtils.setField(service, "serviceDelegateUtil", delegate);
			ReflectionTestUtils.setField(service, "auditFactory", mock(AuditManagerService.class));
			ReflectionTestUtils.setField(service, "retryTemplate", new RetryTemplate());

			TransactionSynchronizationManager.setActualTransactionActive(true);
			TransactionSynchronizationManager.initSynchronization();
			try {
				ReflectionTestUtils.invokeMethod(service, "uploadSyncedPacket", dto);
				assertTrue(Files.getFileAttributeView(packet, DosFileAttributeView.class).readAttributes().isReadOnly());
				for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
					synchronization.afterCommit();
				}
			} finally {
				TransactionSynchronizationManager.clearSynchronization();
				TransactionSynchronizationManager.setActualTransactionActive(false);
			}

			assertTrue(RegistrationClientStatusCode.UPLOAD_SUCCESS_STATUS.getCode().equals(dto.getUploadStatus()));
			assertFalse(Files.getFileAttributeView(packet, DosFileAttributeView.class).readAttributes().isReadOnly());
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
