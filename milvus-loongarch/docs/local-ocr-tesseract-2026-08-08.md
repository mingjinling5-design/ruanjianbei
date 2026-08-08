# 本地 OCR 本地化（Tesseract，2026-08-08）

## 结论

龙芯上 OCR 文字提取已本地化：**Tesseract 5.3.2（系统自带，chi_sim+eng）**，以 systemd 服务常驻 18082。
后端 `AIFIX_AI_OCR_PROVIDER=local-http` 接入；图片描述/视觉理解（qwen）仍走云端。

> 为什么用 Tesseract 而不是 RapidOCR/PaddleOCR：PyPI 无 loong64 版 onnxruntime（实测 `pip download` 无匹配），
> 源码编译 onnxruntime 成本高；麒麟源已自带 tesseract+chi_sim，开箱即用，中文识别可接受。
> 若后续需要更高精度，可再编译 onnxruntime + PP-OCRv4（工作量较大）。

## 服务

`/etc/systemd/system/local-ocr.service`（Python stdlib，无第三方依赖）：

```ini
[Service]
User=vmuser
WorkingDirectory=/home/vmuser/local-ocr
ExecStart=/usr/bin/python3 /home/vmuser/local-ocr/ocr_server.py
Restart=on-failure
```

- 监听 `127.0.0.1:18082`，`POST /ocr`：`{"imageUrl": "<data-url 或 http url>", "prompt": "..."}`
- 响应 `{"text": "..."}`；data-url 直接 base64 解码，http url 则下载后再识别
- 识别命令：`tesseract <img> stdout -l chi_sim+eng --psm 3`

## 后端适配

- 新增 `LocalHttpOcrService`（`service/ai/ocr/`）：调用 `POST {base}/ocr`，解析 `text`
- `AiCapabilityConfig.buildOcrProvider`：provider 为 `local-http`/`local-ocr`/`tesseract` 时使用本地服务
- `application.yml`：`ocr.base-url: ${AIFIX_AI_OCR_BASE_URL:http://127.0.0.1:18082}`

## 生产环境变量

```ini
AIFIX_AI_OCR_PROVIDER="local-http"
AIFIX_AI_OCR_BASE_URL="http://127.0.0.1:18082"
```

## 验证（2026-08-08 实测）

```text
POST 127.0.0.1:18082/ocr (中文测试图) → HTTP 200, 0.49s
  text: 设备型号 DX-2025 凸轮轴正时标记对齐

生产端到端：
  POST /api/ai/vision/extract {"imageUrl":"data:image/png;base64,..."} → 200, 0.73s
  data.content = "设备型号 DX-2025 凸轮轴正时标记对齐"
```

## 已知问题

- BOM 坑：data-url 的 base64 若带 BOM/空白会 `binascii` 报错，服务端已做 `strip().lstrip("\ufeff")` 健壮处理。
- Tesseract 对印刷体/表格一般，手写体差；如比赛素材是印刷手册，够用。