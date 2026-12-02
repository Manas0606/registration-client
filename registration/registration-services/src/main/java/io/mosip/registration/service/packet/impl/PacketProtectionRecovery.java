package io.mosip.registration.service.packet.impl;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.mosip.registration.constants.RegistrationClientStatusCode;
import io.mosip.registration.entity.Registration;
import io.mosip.registration.repositories.RegistrationRepository;

/** Reapply persistent protection to packets left on disk across client restarts. */
@Service
public class PacketProtectionRecovery {
	private static final Logger LOGGER = LoggerFactory.getLogger(PacketProtectionRecovery.class);
	private final RegistrationRepository repository;
	private final Path directory;

	@Autowired
	public PacketProtectionRecovery(RegistrationRepository repository,
			@Value("${object.store.base.location}") String baseLocation,
			@Value("${packet.manager.account.name}") String account) {
		this.repository = repository;
		this.directory = Paths.get(baseLocation, account).toAbsolutePath().normalize();
	}

	@EventListener(ContextRefreshedEvent.class)
	public void reconcile() {
		if (!PacketFileProtection.isSupported() || !Files.exists(directory)) return;
		if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
			LOGGER.error("Packet store is not a real directory: {}", directory);
			return;
		}
		try (DirectoryStream<Path> files = Files.newDirectoryStream(directory)) {
			for (Path file : files) {
				try {
					String name = file.getFileName().toString();
					if (!name.toLowerCase(Locale.ROOT).endsWith(".zip")
							|| !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) continue;
					String packetId = name.substring(0, name.length() - 4);
					Registration registration = repository.findByPacketId(packetId);
					boolean uploaded = registration != null
							&& RegistrationClientStatusCode.UPLOADED_SUCCESSFULLY.getCode()
										.equalsIgnoreCase(registration.getClientStatusCode())
							&& RegistrationClientStatusCode.UPLOAD_SUCCESS_STATUS.getCode()
										.equalsIgnoreCase(registration.getFileUploadStatus());
					PacketFileProtection.setProtected(file, !uploaded);
				} catch (Exception e) {
					LOGGER.error("Could not reconcile packet protection for {}", file, e);
				}
			}
		} catch (IOException e) {
			LOGGER.error("Could not scan packet store for protection recovery: {}", directory, e);
		}
	}
}
