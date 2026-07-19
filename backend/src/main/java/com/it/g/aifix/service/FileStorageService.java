package com.it.g.aifix.service;

import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.config.StorageProperties;
import org.springframework.stereotype.Service;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

@Service
public class FileStorageService {

    private final StorageProperties storageProperties;

    public FileStorageService(StorageProperties storageProperties) {
        this.storageProperties = storageProperties;
    }

    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }
        try {
            Path uploadDir = Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize();
            Files.createDirectories(uploadDir);
            String storedName = UUID.randomUUID() + extensionOf(file.getOriginalFilename());
            Path target = uploadDir.resolve(storedName).normalize();
            if (!target.startsWith(uploadDir)) {
                throw new BusinessException("非法文件名");
            }
            file.transferTo(target);
            String prefix = storageProperties.publicPrefix().endsWith("/")
                    ? storageProperties.publicPrefix().substring(0, storageProperties.publicPrefix().length() - 1)
                    : storageProperties.publicPrefix();
            return prefix + "/" + storedName;
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(500, "文件保存失败");
        }
    }

    public StoredFile load(String publicUrl) {
        if (publicUrl == null || publicUrl.isBlank()) {
            throw new BusinessException(404, "头像尚未设置");
        }
        String prefix = storageProperties.publicPrefix().endsWith("/")
                ? storageProperties.publicPrefix().substring(0, storageProperties.publicPrefix().length() - 1)
                : storageProperties.publicPrefix();
        String expectedPrefix = prefix + "/";
        if (!publicUrl.startsWith(expectedPrefix)) {
            throw new BusinessException(404, "头像文件不存在");
        }
        try {
            Path uploadDir = Path.of(storageProperties.uploadDir()).toAbsolutePath().normalize();
            Path target = uploadDir.resolve(publicUrl.substring(expectedPrefix.length())).normalize();
            if (!target.startsWith(uploadDir) || !Files.isRegularFile(target)) {
                throw new BusinessException(404, "头像文件不存在");
            }
            Resource resource = new UrlResource(target.toUri());
            String contentType = Files.probeContentType(target);
            return new StoredFile(resource, contentType == null ? "application/octet-stream" : contentType);
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(404, "头像文件不存在");
        }
    }

    public record StoredFile(Resource resource, String contentType) {
    }

    private String extensionOf(String filename) {
        if (filename == null || filename.isBlank()) {
            return "";
        }
        int index = filename.lastIndexOf('.');
        if (index < 0 || index == filename.length() - 1) {
            return "";
        }
        String extension = filename.substring(index).toLowerCase(Locale.ROOT);
        return extension.length() > 16 ? "" : extension;
    }
}
