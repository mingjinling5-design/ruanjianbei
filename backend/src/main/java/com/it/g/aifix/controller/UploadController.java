package com.it.g.aifix.controller;

import com.it.g.aifix.common.ApiResponse;
import com.it.g.aifix.service.FileStorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/upload")
@Tag(name = "文件上传", description = "通用文件上传与存储接口")
public class UploadController {

    private final FileStorageService fileStorageService;

    public UploadController(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @PostMapping
    @Operation(summary = "上传文件", description = "上传文件到本地存储目录，并返回可访问路径。")
    public ApiResponse<String> upload(@RequestPart("file") MultipartFile file) {
        String fileUrl = fileStorageService.store(file);
        return new ApiResponse<>(200, "文件上传成功！正在后台解析并写入向量数据库...", fileUrl);
    }
}
