package it.projectwork.easydoctor.service;

import it.projectwork.easydoctor.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ReportStorageService {

    private static final Map<String, Set<String>> ALLOWED_TYPES = Map.of(
            ".pdf", Set.of("application/pdf"),
            ".png", Set.of("image/png"),
            ".jpg", Set.of("image/jpeg"),
            ".jpeg", Set.of("image/jpeg"),
            ".webp", Set.of("image/webp")
    );

    private final Path storageRoot;
    private final long maxFileSize;

    public ReportStorageService(@Value("${app.reports.storage-path:./data/reports}") String storagePath,
                                @Value("${app.reports.max-file-size:10485760}") long maxFileSize) {
        this.storageRoot = Path.of(storagePath).toAbsolutePath().normalize();
        this.maxFileSize = maxFileSize;
        try {
            Files.createDirectories(storageRoot);
        } catch (IOException exception) {
            throw new IllegalStateException("Impossibile inizializzare l'archivio dei referti", exception);
        }
    }

    public StoredUpload store(MultipartFile file) {
        ValidatedFile validated = validate(file);
        String storedFilename = UUID.randomUUID() + validated.extension();
        Path destination = safePath(storedFilename);
        try (InputStream input = file.getInputStream()) {
            Files.copy(input, destination, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new IllegalStateException("Impossibile salvare il referto", exception);
        }
        return new StoredUpload(validated.originalFilename(), storedFilename, validated.contentType(), file.getSize());
    }

    public Resource load(String storedFilename) {
        try {
            Resource resource = new UrlResource(safePath(storedFilename).toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new IllegalStateException("File del referto non disponibile");
            }
            return resource;
        } catch (MalformedURLException exception) {
            throw new IllegalStateException("File del referto non disponibile", exception);
        }
    }

    public void delete(String storedFilename) {
        try {
            Files.deleteIfExists(safePath(storedFilename));
        } catch (IOException exception) {
            throw new IllegalStateException("Impossibile eliminare il file del referto", exception);
        }
    }

    public void validateAll(Iterable<MultipartFile> files) {
        files.forEach(this::validate);
    }

    private ValidatedFile validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Seleziona un file non vuoto");
        }
        if (file.getSize() > maxFileSize) {
            throw new BadRequestException("Ogni referto può avere una dimensione massima di 10 MB");
        }
        String originalFilename = StringUtils.cleanPath(
                file.getOriginalFilename() == null ? "referto" : file.getOriginalFilename());
        if (originalFilename.contains("..") || originalFilename.isBlank()) {
            throw new BadRequestException("Nome del file non valido");
        }
        int extensionIndex = originalFilename.lastIndexOf('.');
        String extension = extensionIndex >= 0
                ? originalFilename.substring(extensionIndex).toLowerCase(Locale.ROOT) : "";
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED_TYPES.getOrDefault(extension, Set.of()).contains(contentType)) {
            throw new BadRequestException("Formato non supportato. Usa PDF, PNG, JPG o WEBP");
        }
        return new ValidatedFile(originalFilename, extension, contentType);
    }

    private Path safePath(String storedFilename) {
        Path resolved = storageRoot.resolve(storedFilename).normalize();
        if (!resolved.startsWith(storageRoot)) {
            throw new IllegalStateException("Percorso del referto non valido");
        }
        return resolved;
    }

    public record StoredUpload(String originalFilename, String storedFilename, String contentType, long size) {
    }

    private record ValidatedFile(String originalFilename, String extension, String contentType) {
    }
}
