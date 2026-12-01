package io.mosip.registration.test.packetStatusSync;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;

import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import io.mosip.registration.constants.RegistrationClientStatusCode;
import io.mosip.registration.constants.RegistrationConstants;
import io.mosip.registration.dao.RegPacketStatusDAO;
import io.mosip.registration.entity.Registration;
import io.mosip.registration.service.packet.impl.RegPacketStatusServiceImpl;

public class RegPacketDeletionGuardTest {

	@Test
	public void keepsPacketUntilLocalUploadSucceeds() throws Exception {
		Path directory = Files.createTempDirectory("pending-packet-test");
		Path packet = directory.resolve("packet.zip");
		try {
			Files.write(packet, new byte[] { 1 });
			Registration registration = registration(directory);
			registration.setClientStatusCode(RegistrationClientStatusCode.META_INFO_SYN_SERVER.getCode());
			registration.setFileUploadStatus(RegistrationClientStatusCode.UPLOAD_ERROR_STATUS.getCode());
			RegPacketStatusDAO dao = mock(RegPacketStatusDAO.class);

			service(dao).deleteRegistrations(Collections.singletonList(registration));

			assertTrue(Files.exists(packet));
			verify(dao, never()).delete(registration);
		} finally {
			Files.deleteIfExists(packet);
			Files.deleteIfExists(directory);
		}
	}

	@Test
	public void deletesPacketAndRecordAfterUpload() throws Exception {
		Path directory = Files.createTempDirectory("uploaded-packet-test");
		Path packet = directory.resolve("packet.zip");
		Path acknowledgement = directory.resolve("packet_Ack.html");
		try {
			Files.write(packet, new byte[] { 1 });
			Files.write(acknowledgement, new byte[] { 1 });
			Registration registration = registration(directory);
			registration.setClientStatusCode(RegistrationClientStatusCode.UPLOADED_SUCCESSFULLY.getCode());
			registration.setFileUploadStatus(RegistrationClientStatusCode.UPLOAD_SUCCESS_STATUS.getCode());
			RegPacketStatusDAO dao = mock(RegPacketStatusDAO.class);

			service(dao).deleteRegistrations(Collections.singletonList(registration));

			assertFalse(Files.exists(packet));
			assertFalse(Files.exists(acknowledgement));
			verify(dao).delete(registration);
		} finally {
			Files.deleteIfExists(packet);
			Files.deleteIfExists(acknowledgement);
			Files.deleteIfExists(directory);
		}
	}

	private Registration registration(Path directory) {
		Registration registration = new Registration();
		registration.setPacketId("packet");
		registration.setAckFilename(directory.resolve("packet_Ack.html").toString());
		registration.setServerStatusCode(RegistrationConstants.PACKET_STATUS_CODE_PROCESSED);
		return registration;
	}

	private RegPacketStatusServiceImpl service(RegPacketStatusDAO dao) {
		RegPacketStatusServiceImpl service = new RegPacketStatusServiceImpl();
		ReflectionTestUtils.setField(service, "regPacketStatusDAO", dao);
		return service;
	}
}
