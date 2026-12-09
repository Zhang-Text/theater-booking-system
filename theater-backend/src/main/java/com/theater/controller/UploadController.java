package com.theater.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import com.theater.annotation.RequirePermission;
import com.theater.common.BusinessException;
import com.theater.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 文件上传接口
 * <p>
 * 只做一件事：把剧目海报存到本地磁盘，返回一个可以直接放进 img src 的相对路径。
 * <p>
 * 为什么用本地磁盘而不是对象存储？
 * 这是个课程/毕设级项目，本地存储不依赖任何第三方账号，clone 下来就能跑；
 * 真要上云，把 transferTo 换成 OSS 的 putObject 即可，接口签名不用动。
 * <p>
 * 安全上做了四道校验：
 * 1. 登录校验 —— AuthInterceptor 已经拦住未登录请求
 * 2. 权限校验 —— @RequirePermission("play:add")，普通购票用户传不了文件
 * 3. 后缀白名单 + Content-Type 双校验，防止上传 jsp/php 之类可执行文件
 * 4. 文件名由后端用 UUID 重新生成，不信任前端传来的原始文件名，杜绝路径穿越（../../etc/passwd）
 */
@Slf4j
@RestController
@RequestMapping("/upload")
@Tag(name = "文件上传", description = "剧目海报与用户头像上传")
public class UploadController {

    /** 允许的图片后缀（统一转小写比较） */
    private static final Set<String> ALLOWED_EXT =
            new HashSet<>(Arrays.asList("jpg", "jpeg", "png", "webp", "gif"));

    /** 单张图片大小上限：5MB */
    private static final long MAX_SIZE = 5L * 1024 * 1024;

    /** 上传根目录，默认项目运行目录下的 uploads，可用配置覆盖 */
    @Value("${theater.upload.path:./uploads}")
    private String uploadPath;

    /** 对外访问前缀，与 WebMvcConfig 里的静态资源映射保持一致 */
    @Value("${theater.upload.url-prefix:/files}")
    private String urlPrefix;

    /**
     * 上传剧目海报
     *
     * @param file 表单字段名必须是 file，前端 FormData 里 append('file', xxx) 要对应
     * @return url：相对路径（如 /files/202612/9f8c...jpg），前端拼上 /api 前缀即可访问
     */
    @PostMapping("/poster")
    @RequirePermission("play:add")
    public Result<Map<String, String>> uploadPoster(@RequestParam("file") MultipartFile file) {
        return Result.success("上传成功", save(file, "海报"));
    }

    /**
     * 上传头像
     * <p>
     * 与海报的区别只有权限：海报是后台运营动作，要求 play:add；
     * 头像是每个登录用户都能改的，只要登录即可（AuthInterceptor 已兜住）。
     * 落盘逻辑完全复用，避免两处校验规则写岔导致头像能传可执行文件。
     */
    @PostMapping("/avatar")
    public Result<Map<String, String>> uploadAvatar(@RequestParam("file") MultipartFile file) {
        return Result.success("上传成功", save(file, "头像"));
    }

    /**
     * 统一的图片落盘逻辑
     * <p>
     * 四道校验都在这里，海报和头像共用：
     * 1. 非空 + 大小限制
     * 2. 后缀白名单
     * 3. Content-Type 必须是 image/*
     * 4. 文件名由后端 UUID 生成，不信任前端原始名
     */
    private Map<String, String> save(MultipartFile file, String bizName) {
        // ---------- 1. 基础校验 ----------
        if (file == null || file.isEmpty()) {
            throw BusinessException.of("请选择要上传的图片");
        }
        if (file.getSize() > MAX_SIZE) {
            throw BusinessException.of("图片不能超过 5MB，请压缩后再上传");
        }

        String ext = extOf(file.getOriginalFilename());
        if (!ALLOWED_EXT.contains(ext)) {
            throw BusinessException.of("只支持 jpg / jpeg / png / webp / gif 格式");
        }

        // 光看后缀不够，再校验一次 Content-Type，避免改后缀绕过
        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw BusinessException.of("文件类型不合法，请上传图片文件");
        }

        // ---------- 2. 生成存储路径：uploads/202612/uuid.jpg ----------
        String datePart = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + ext;

        File dir = new File(uploadPath, datePart);
        if (!dir.exists() && !dir.mkdirs()) {
            log.error("创建上传目录失败: {}", dir.getAbsolutePath());
            throw BusinessException.of("创建上传目录失败，请检查 theater.upload.path 配置");
        }

        // ---------- 3. 落盘 ----------
        File target = new File(dir, fileName);
        try {
            // 注意用 getAbsoluteFile()：相对路径下 transferTo 会以容器临时目录为基准，容易踩坑
            file.transferTo(target.getAbsoluteFile());
        } catch (IOException e) {
            log.error("{}保存失败: {}", bizName, target.getAbsolutePath(), e);
            throw BusinessException.of("图片保存失败，请重试");
        }

        String url = urlPrefix + "/" + datePart + "/" + fileName;
        log.info("{}上传成功: {} ({} KB)", bizName, url, file.getSize() / 1024);

        Map<String, String> data = new HashMap<>(4);
        data.put("url", url);
        data.put("name", file.getOriginalFilename());
        data.put("size", String.valueOf(file.getSize()));
        return data;
    }

    /**
     * 取文件后缀并转小写；没有后缀直接拒绝，避免存出无扩展名的文件
     */
    private String extOf(String originalName) {
        if (!StringUtils.hasText(originalName) || originalName.lastIndexOf('.') < 0) {
            throw BusinessException.of("文件名缺少后缀，无法识别图片格式");
        }
        return originalName.substring(originalName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}
