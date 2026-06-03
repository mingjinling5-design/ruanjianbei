package com.it.g.aifix.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.it.g.aifix.common.BusinessException;
import com.it.g.aifix.dto.HybridRetrievalResponse;
import com.it.g.aifix.dto.HybridSearchRequest;
import com.it.g.aifix.entity.Device;
import com.it.g.aifix.mapper.DeviceMapper;
import com.it.g.aifix.service.vector.VectorSearchFilter;
import org.springframework.stereotype.Service;

@Service
public class MultimodalRagApiService {

    private final HybridRetrievalService hybridRetrievalService;
    private final DeviceMapper deviceMapper;

    public MultimodalRagApiService(HybridRetrievalService hybridRetrievalService, DeviceMapper deviceMapper) {
        this.hybridRetrievalService = hybridRetrievalService;
        this.deviceMapper = deviceMapper;
    }

    public HybridRetrievalResponse hybridSearch(HybridSearchRequest request) {
        if (request == null || request.text() == null || request.text().isBlank()) {
            throw BusinessException.badRequest("Search text must not be blank");
        }
        Device device = resolveDevice(request.deviceModel());
        String queryText = buildQueryText(request.text(), request.deviceModel());
        return hybridRetrievalService.retrieve(
                queryText,
                new VectorSearchFilter(
                        device == null ? null : device.getId(),
                        request.documentId(),
                        blankToNull(request.fileType()),
                        blankToNull(request.sourceType())
                ),
                request.topK(),
                request.imageTopK()
        );
    }

    private Device resolveDevice(String deviceModel) {
        if (deviceModel == null || deviceModel.isBlank()) {
            return null;
        }
        return deviceMapper.selectList(new LambdaQueryWrapper<Device>()
                        .eq(Device::getDeleted, 0)
                        .eq(Device::getStatus, 1)
                        .and(wrapper -> wrapper.eq(Device::getDeviceModel, deviceModel.strip())
                                .or()
                                .like(Device::getDeviceModel, deviceModel.strip()))
                        .orderByAsc(Device::getId)
                        .last("LIMIT 1"))
                .stream()
                .findFirst()
                .orElse(null);
    }

    private String buildQueryText(String text, String deviceModel) {
        String normalizedText = text == null ? "" : text.strip();
        if (deviceModel == null || deviceModel.isBlank()) {
            return normalizedText;
        }
        return normalizedText + "\ndeviceModel: " + deviceModel.strip();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
