package com.dksys.biz.util;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import javax.annotation.PostConstruct;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * HEVC(H.265) MP4 동영상을 브라우저 범용 호환 포맷(H.264 + AAC)으로 자동 변환·캐시하는 유틸리티.
 * - ffmpeg/ffprobe 미설치 또는 변환 실패 시 원본 파일을 그대로 반환(Fail-Safe).
 * - 동일 파일 동시 요청은 파일별 락으로 중복 변환 방지, 전체 동시 변환 수는 Semaphore로 제한.
 */
@Component
public class VideoTranscodeUtil {

    private static final Logger log = LoggerFactory.getLogger(VideoTranscodeUtil.class);
    private static final String CACHE_DIR_NAME = ".h264_cache";
    private static final int NON_HEVC_CACHE_LIMIT = 2000;

    @Value("${app.ffmpeg.enabled:true}")
    private boolean enabled;

    @Value("${app.ffmpeg.path:ffmpeg}")
    private String ffmpegPath;

    @Value("${app.ffmpeg.ffprobe-path:ffprobe}")
    private String ffprobePath;

    @Value("${app.ffmpeg.timeout-seconds:180}")
    private int timeoutSeconds;

    @Value("${app.ffmpeg.max-concurrent:2}")
    private int maxConcurrent;

    private Semaphore transcodeSemaphore;
    private final ConcurrentHashMap<String, Object> fileLocks = new ConcurrentHashMap<String, Object>();
    private final ConcurrentHashMap<String, Boolean> nonHevcCache = new ConcurrentHashMap<String, Boolean>();
    private volatile boolean binaryMissingLogged = false;

    @PostConstruct
    public void init() {
        int permits = maxConcurrent > 0 ? maxConcurrent : 2;
        this.transcodeSemaphore = new Semaphore(permits);
    }

    /**
     * MP4 파일이 HEVC(H.265) 코덱인 경우 H.264 캐시 파일로 변환해 반환한다.
     * H.264 등 일반 코덱이거나 변환 불가 시 원본 파일을 그대로 반환한다.
     */
    public File ensureWebCompatibleMp4(File originalFile) {
        if (!enabled || originalFile == null || !originalFile.exists() || !originalFile.isFile() || originalFile.length() == 0L) {
            return originalFile;
        }
        String fileName = originalFile.getName();
        if (!fileName.toLowerCase().endsWith(".mp4")) {
            return originalFile;
        }

        File cacheFile = resolveCacheFile(originalFile);
        if (isValidCache(cacheFile, originalFile)) {
            return cacheFile;
        }

        String cacheKey = buildCacheKey(originalFile);
        if (Boolean.TRUE.equals(nonHevcCache.get(cacheKey))) {
            return originalFile;
        }

        Object lock = fileLocks.computeIfAbsent(cacheKey, k -> new Object());
        try {
            synchronized (lock) {
                if (isValidCache(cacheFile, originalFile)) {
                    return cacheFile;
                }
                if (Boolean.TRUE.equals(nonHevcCache.get(cacheKey))) {
                    return originalFile;
                }

                String codec = probeVideoCodec(originalFile);
                if (codec == null) {
                    // ffprobe 미설치 또는 프로브 실패: 캐시하지 않고 원본 반환
                    return originalFile;
                }
                if (!"hevc".equals(codec) && !"h265".equals(codec)) {
                    putNonHevcCache(cacheKey);
                    return originalFile;
                }

                return transcodeHevcToH264(originalFile, cacheFile);
            }
        } finally {
            fileLocks.remove(cacheKey, lock);
        }
    }

    private File resolveCacheFile(File originalFile) {
        File parent = originalFile.getParentFile();
        File cacheDir = (parent != null) ? new File(parent, CACHE_DIR_NAME) : new File(CACHE_DIR_NAME);
        return new File(cacheDir, originalFile.getName());
    }

    private boolean isValidCache(File cacheFile, File originalFile) {
        return cacheFile != null
                && cacheFile.exists()
                && cacheFile.isFile()
                && cacheFile.length() > 0L
                && cacheFile.lastModified() >= originalFile.lastModified();
    }

    private String buildCacheKey(File file) {
        try {
            return file.getCanonicalPath() + "|" + file.lastModified() + "|" + file.length();
        } catch (IOException e) {
            return file.getAbsolutePath() + "|" + file.lastModified() + "|" + file.length();
        }
    }

    private void putNonHevcCache(String cacheKey) {
        if (nonHevcCache.size() >= NON_HEVC_CACHE_LIMIT) {
            nonHevcCache.clear();
        }
        nonHevcCache.put(cacheKey, Boolean.TRUE);
    }

    private String probeVideoCodec(File file) {
        Process process = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    ffprobePath,
                    "-v", "error",
                    "-select_streams", "v:0",
                    "-show_entries", "stream=codec_name",
                    "-of", "default=nw=1:nk=1",
                    file.getAbsolutePath()
            );
            pb.redirectErrorStream(true);
            process = pb.start();

            String output = readStream(process.getInputStream());
            boolean finished = process.waitFor(15, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                log.warn("ffprobe timeout: {}", file.getName());
                return null;
            }
            if (process.exitValue() != 0) {
                log.warn("ffprobe failed (exit={}): {}", process.exitValue(), file.getName());
                return null;
            }
            String trimmed = output != null ? output.trim().toLowerCase() : "";
            int nl = trimmed.indexOf('\n');
            if (nl >= 0) {
                trimmed = trimmed.substring(0, nl).trim();
            }
            return trimmed.isEmpty() ? null : trimmed;
        } catch (IOException e) {
            if (!binaryMissingLogged) {
                binaryMissingLogged = true;
                log.warn("ffprobe/ffmpeg 실행 불가(미설치 또는 PATH 누락). 원본 MP4로 fallback 합니다: {}", e.getMessage());
            }
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (process != null) {
                process.destroyForcibly();
            }
            return null;
        }
    }

    private File transcodeHevcToH264(File originalFile, File cacheFile) {
        File cacheDir = cacheFile.getParentFile();
        if (cacheDir != null && !cacheDir.exists() && !cacheDir.mkdirs() && !cacheDir.exists()) {
            log.warn("H.264 캐시 디렉터리 생성 실패: {}", cacheDir.getName());
            return originalFile;
        }

        boolean acquired = false;
        File tempFile = new File(cacheDir, originalFile.getName() + ".tmp." + UUID.randomUUID().toString().replace("-", "") + ".mp4");
        Process process = null;
        try {
            acquired = transcodeSemaphore.tryAcquire(30, TimeUnit.SECONDS);
            if (!acquired) {
                log.warn("ffmpeg 변환 대기 초과, 원본 반환: {}", originalFile.getName());
                return originalFile;
            }

            long startMs = System.currentTimeMillis();
            ProcessBuilder pb = new ProcessBuilder(
                    ffmpegPath,
                    "-y",
                    "-i", originalFile.getAbsolutePath(),
                    "-map", "0:v:0",
                    "-map", "0:a?",
                    "-c:v", "libx264",
                    "-preset", "fast",
                    "-crf", "23",
                    "-pix_fmt", "yuv420p",
                    "-c:a", "aac",
                    "-b:a", "128k",
                    "-movflags", "+faststart",
                    tempFile.getAbsolutePath()
            );
            pb.redirectErrorStream(true);
            process = pb.start();

            // 프로세스 출력 버퍼 데드락 방지용 드레인 스레드
            final InputStream procStream = process.getInputStream();
            final StringBuilder errTail = new StringBuilder();
            Thread drainThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(procStream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            if (errTail.length() > 1500) {
                                errTail.delete(0, errTail.length() - 800);
                            }
                            errTail.append(line).append('\n');
                        }
                    } catch (IOException ignore) {
                    }
                }
            }, "ffmpeg-drain");
            drainThread.setDaemon(true);
            drainThread.start();

            int waitSec = timeoutSeconds > 0 ? timeoutSeconds : 180;
            boolean finished = process.waitFor(waitSec, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                log.warn("ffmpeg HEVC->H.264 변환 타임아웃({}s): {}", waitSec, originalFile.getName());
                return originalFile;
            }
            drainThread.join(2000L);

            if (process.exitValue() == 0 && tempFile.exists() && tempFile.length() > 0L) {
                Files.move(tempFile.toPath(), cacheFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                log.info("HEVC->H.264 자동 변환 완료: {} ({}ms)", originalFile.getName(), (System.currentTimeMillis() - startMs));
                return cacheFile;
            }

            log.warn("ffmpeg HEVC->H.264 변환 실패(exit={}): {} | {}", process.exitValue(), originalFile.getName(), errTail.toString().trim());
            return originalFile;
        } catch (IOException e) {
            if (!binaryMissingLogged) {
                binaryMissingLogged = true;
                log.warn("ffmpeg 실행 불가(미설치 또는 PATH 누락). 원본 MP4로 fallback 합니다: {}", e.getMessage());
            }
            return originalFile;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (process != null) {
                process.destroyForcibly();
            }
            return originalFile;
        } finally {
            if (tempFile.exists()) {
                tempFile.delete();
            }
            if (acquired) {
                transcodeSemaphore.release();
            }
        }
    }

    private String readStream(InputStream is) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }
}
