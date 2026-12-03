package com.dksys.biz.admin.cm.cm08;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.util.FileCopyUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import com.dksys.biz.admin.cm.cm08.mapper.CM08Mapper;
import com.dksys.biz.admin.cm.cm08.service.CM08Svc;
import com.dksys.biz.admin.cm.cm15.service.CM15Svc;
import com.dksys.biz.admin.cm.cm25.service.CM25Svc;
import com.dksys.biz.cmn.vo.PaginationInfo;
import com.dksys.biz.config.RequestUtils;
import com.dksys.biz.util.MessageUtils;
import com.dksys.biz.util.VideoTranscodeUtil;

@Controller
@RequestMapping("/admin/cm/cm08")
public class CM08Ctr {

	private static final int REPORT_IMAGE_MAX_LENGTH = 2000;
	private static final float REPORT_JPEG_QUALITY = 0.9f;
	
	@Autowired
	MessageUtils messageUtils;

	@Autowired
	VideoTranscodeUtil videoTranscodeUtil;
	
	@Autowired
	CM08Svc cm08Svc;

	@Autowired
	CM25Svc cm25Svc;

	@Autowired
    CM08Mapper cm08Mapper;
 	
	@Autowired
	CM15Svc cm15Svc;
	
	@Value("${spring.servlet.multipart.max-file-size:2000MB}")
	private String maxFileSize;

	@Value("${file.uploadDir}")
	private String uploadDir;

	@PostMapping(value = "/getMaxFileSize")
	public String getMaxFileSize(ModelMap model) {
		model.addAttribute("maxFileSize", maxFileSize);
		model.addAttribute("resultCode", 200);
		return "jsonView";
	}
	
	@PostMapping(value="/fileDownInfo")
	public String fileDownInfo(@RequestBody Map<String, String> param, ModelMap model) throws Exception {
		Map<String, String> fileInfo = cm08Svc.selectFileInfo(param.get("fileKey"));
		model.addAttribute("fileInfo", fileInfo);
		return "jsonView";
	}
	
	@PostMapping(value="/fileDownInfoUser")
	public String fileDownInfoUser(@RequestBody Map<String, String> param, ModelMap model) throws Exception {
    	//-----------------------------------------------
    	//parameter 정보
    	//  fileKey : 이동하고자 하는 파일 일련번호
    	//  userId  : 이동 작업을 실행하는 사용자 ID
    	//-----------------------------------------------		
	   	//해당 파일이 보관된 디렉토리 다운로드 권한이 있어야 작업 가능    		
    	Map<String, String> tempParam = new HashMap<String, String>();
    	
    	//해당 디렉토리 다운로드 권한이 있어야 작업 가능 (사용자별 접근권한 체크로 임의의 값이 오면 해당 폴더 권한이 있어야 조회됨    	
    	tempParam.putAll(param);
    	tempParam.put("jobType", "fileDown");
		Map<String, String> fileInfo = cm08Svc.selectFileInfoUser(tempParam);

    	//
    	if (null != fileInfo.get("fileName")) {
    		model.addAttribute("resultCode", 200);
    		model.addAttribute("resultMessage", messageUtils.getMessage("excute"));
    		model.addAttribute("fileInfo", fileInfo);
    		model.addAttribute("fileInfo", fileInfo);
    	}else {
			model.addAttribute("resultCode", 500);
    		model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
    	}
    	
		return "jsonView";
	}
	

    @GetMapping(value="/fileDownloadAuth2")
    public void fileDownloadAuth2(@RequestParam Map<String, String> param, HttpServletRequest request, HttpServletResponse response) throws Exception {

	    String source = request.getHeader("X-GBS-Source");
	    if (!"pdfjs-viewer".equals(source)) {
	        System.out.println("주소창/링크 등 기타 요청일 가능성");
	        String json = "{\"error\":\"정상적인 접근이 아닙니다.\"}";

	        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
	        response.setContentType("application/json;charset=UTF-8");
	        response.getWriter().write(json);
	        response.getWriter().flush();
	        return;  // 이후 파일 다운로드 로직 실행하지 않도록 종료
	    }
        
        //-----------------------------------------------
        //parameter 정보
        //  fileKey : 이동하고자 하는 파일 일련번호
        //  userId  : 이동 작업을 실행하는 사용자 ID
        //-----------------------------------------------       
        //해당 디렉토리 다운로드 권한이 있어야 작업 가능
        Map<String, String> tempParam = new HashMap<String, String>();
        tempParam.putAll(param);
        tempParam.put("jobType", "fileDown");
//      String userId = request.getParameter("userId");

		// 일반 경로랑 도면 경로 분기 처리
		Map<String, String> fileInfo;
		if ("Y".equals(param.get("dwFlag"))) {
			fileInfo = cm08Mapper.dwgFileDownInfo(tempParam);		// 도면 파일 경로 조회
		} else {
			fileInfo = cm08Svc.selectFileInfoUser(tempParam);
		}
        //
        if (fileInfo == null || fileInfo.get("fileName") == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            response.setContentType("text/plain; charset=UTF-8");
            response.getWriter().write("권한이 없거나 파일 정보를 찾을 수 없습니다.");
            return;
        } 
        
        if (null != fileInfo.get("fileName"))  {
        	String filePath = "";
        	if ("Y".equals(param.get("dwFlag"))) {
        		filePath = fileInfo.get("filePath") + "\\" +fileInfo.get("fileName");		// 도면 파일 경로 조합
        	} else {
        		filePath = fileInfo.get("filePath") + fileInfo.get("fileKey")+ '_' + fileInfo.get("fileName");
        	}
           
            File file = new File(filePath);
			
            
            if (!file.exists() || !file.isFile()) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                response.setContentType("text/plain; charset=UTF-8");
                response.getWriter().write("파일이 존재하지 않습니다.");
                return;
            }
            
            // ===== 1) 이력 START insert =====
            long dlHistId = cm08Svc.nextDlHistId();

            Map<String, Object> hist = new HashMap<>();
            hist.put("dlHistId", dlHistId);

            hist.put("fileKey", fileInfo.get("fileKey"));
            hist.put("fileName", fileInfo.get("fileName")); 
            hist.put("filePath", fileInfo.get("filePath"));

            hist.put("userId", tempParam.get("userId"));

            hist.put("deviceType", RequestUtils.detectDeviceType(RequestUtils.getUserAgent()));
            hist.put("clientIp", RequestUtils.getClientIp());
            hist.put("xffIp", RequestUtils.getClientIp());
            hist.put("userAgent", RequestUtils.cut(RequestUtils.getUserAgent(), 900));
            hist.put("referer", RequestUtils.cut(request.getHeader("Referer"), 900));

            String reqId = UUID.randomUUID().toString().replace("-", "");
            hist.put("reqId", reqId);
            hist.put("reqUri", RequestUtils.cut(request.getRequestURI(), 900));
            hist.put("httpMethod", request.getMethod());

            cm08Svc.insertDnldStart(hist);

            // ===== 2) 스트리밍 다운로드 =====
            BufferedInputStream bis = null;
            ServletOutputStream sos = null;

            long bytesSent = 0L;
            
            try{
				String fileName = file.getName().substring(file.getName().indexOf("_") + 1); // 실제 파일명 추출
				String extension = fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase(); // 확장자 추출
				File streamFile = "mp4".equals(extension) ? videoTranscodeUtil.ensureWebCompatibleMp4(file) : file;

				// Content-Type 및 Content-Disposition 설정
				String contentType = "application/octet-stream";
				String dispositionType = "attachment";

				if (Arrays.asList("pdf", "jpg", "jpeg", "jfif", "png", "heic", "mp4").contains(extension)) {
			        if ("pdf".equals(extension)) contentType = "application/pdf";
			        if ("jpg".equals(extension) || "jpeg".equals(extension) || "jfif".equals(extension)) contentType = "image/jpeg";
			        if ("png".equals(extension)) contentType = "image/png";
			        if ("heic".equals(extension)) contentType = "image/heic";
			        if ("mp4".equals(extension)) contentType = "video/mp4";
			        dispositionType = "inline";
			    } // 필요한 경우 다른 이미지 포맷 추가 가능

				response.setContentType(contentType + "; charset=UTF-8");
				response.setContentLengthLong(streamFile.length());
				response.setHeader("Content-Disposition",
						dispositionType + "; filename=\"" + java.net.URLEncoder.encode(fileName, "UTF-8").replaceAll("\\+", "%20") + "\"");
				response.setHeader("X-Request-Id", reqId);
				
                OutputStream out = response.getOutputStream();
                FileInputStream fis = null;
                
                try {
                    fis = new FileInputStream(streamFile);
                    //FileCopyUtils 은  int로 응답하므로 대용량(2GB 초과)시 문제 발생
                    bytesSent = FileCopyUtils.copy(fis, out);
                    out.flush();
                    
                	// ===== 3) 성공 END update =====
                    Map<String, Object> end = new HashMap<>();
                    end.put("dlHistId", dlHistId);
                    end.put("resultCd", "S");
                    end.put("httpStatus", 200);
                    end.put("bytesSent", bytesSent);
                    end.put("errMsg", null);
                    cm08Svc.updateDnldEnd(end);
                    
                    
                } catch (Exception e) {
                    // ===== 4) 실패 END update =====
                    Map<String, Object> end = new HashMap<>();
                    end.put("dlHistId", dlHistId);
                    end.put("resultCd", "F");
                    end.put("httpStatus", response.isCommitted() ? 200 : 500);
                    end.put("bytesSent", bytesSent);
                    end.put("errMsg", RequestUtils.cut(e.toString(), 1800));
                    try { cm08Svc.updateDnldEnd(end); } catch (Exception ignore) {}
                    
                    e.printStackTrace();
                    // 파일 복사 중 오류 발생 시, 응답을 재설정하고 오류 메시지를 본문에 출력
                    response.reset(); // 이미 버퍼에 쓰여진 데이터 및 헤더 초기화
                    response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                    response.setContentType("text/plain; charset=UTF-8");
                    response.getWriter().write("파일 전송 중 오류 발생: " + e.getMessage());
                } finally {
                    if (fis != null) { try { fis.close(); } catch (Exception e2) {}}
                    if (out != null) { try { out.close(); } catch (Exception e2) {}}
                }
                
            } catch(IOException e){
                // ===== 4) 실패 END update =====
                Map<String, Object> end = new HashMap<>();
                end.put("dlHistId", dlHistId);
                end.put("resultCd", "F");
                end.put("httpStatus", response.isCommitted() ? 200 : 500);
                end.put("bytesSent", bytesSent);
                end.put("errMsg", RequestUtils.cut(e.toString(), 1800));
                try { cm08Svc.updateDnldEnd(end); } catch (Exception ignore) {}
                
                e.printStackTrace();
                // 파일 복사 중 오류 발생 시, 응답을 재설정하고 오류 메시지를 본문에 출력
                response.reset(); // 이미 버퍼에 쓰여진 데이터 및 헤더 초기화
                response.setContentType("text/plain; charset=UTF-8");
                response.setCharacterEncoding("UTF-8");
                response.getWriter().write("파일 전송 중 오류 발생: " + e.getMessage());
            } finally{
                if (bis != null) { try { bis.close(); } catch (Exception e) { } }
                if (sos != null) { try { sos.close(); } catch (Exception e) { } }
            }
        }       
    }

    /**
     * UbiReport HTML5 뷰어에서 영수증 이미지를 렌더링할 때 사용하는 스트리밍 엔드포인트.
     * WAS가 DB서버의 공유 스토리지(D:/gunyang/upload)에서 파일을 읽어 브라우저로 스트리밍한다.
     */
	@GetMapping(value = "/ubiReportImage")
	public void ubiReportImage(@RequestParam String fileKey,
                               @RequestParam(required = false) String coCd,
                               @RequestParam(required = false) String expendNo,
                               @RequestParam(required = false) String pageNo,
                               HttpServletRequest request,
                               HttpServletResponse response) throws Exception {
	    if (pageNo != null && !pageNo.trim().isEmpty()) {
	        Map<String, String> pdfImageParam = new HashMap<>();
	        pdfImageParam.put("coCd", coCd);
	        pdfImageParam.put("expendNo", expendNo);
	        pdfImageParam.put("fileKey", fileKey);
	        pdfImageParam.put("pageNo", pageNo);

	        Map<String, String> pdfImageInfo = cm25Svc.selectExpendPdfImageInfo(pdfImageParam);
	        if (pdfImageInfo == null
	                || pdfImageInfo.get("imageFileName") == null
	                || pdfImageInfo.get("imageFilePath") == null) {
	            response.sendError(HttpServletResponse.SC_NOT_FOUND);
	            return;
	        }

	        Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
	        Path imageDir = Paths.get(pdfImageInfo.get("imageFilePath")).toAbsolutePath().normalize();
	        Path imagePath = imageDir.resolve(pdfImageInfo.get("imageFileName")).normalize();
	        if (!imageDir.startsWith(baseDir)
	                || !imagePath.startsWith(imageDir)
	                || !Files.isRegularFile(imagePath)) {
	            response.sendError(HttpServletResponse.SC_NOT_FOUND);
	            return;
	        }

	        response.setContentType("image/jpeg");
	        response.setHeader("Content-Disposition", "inline");
	        response.setHeader("Cache-Control", "no-store");
	        response.setContentLengthLong(Files.size(imagePath));
	        Files.copy(imagePath, response.getOutputStream());
	        return;
	    }

        Map<String, String> fileInfo = cm08Svc.selectFileInfo(fileKey);
        if (fileInfo == null
                || fileInfo.get("fileName") == null
                || fileInfo.get("filePath") == null
                || !"Y".equalsIgnoreCase(fileInfo.get("useYn"))) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        Path baseDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path storedDir = Paths.get(fileInfo.get("filePath")).toAbsolutePath().normalize();
        if (!storedDir.startsWith(baseDir)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String fileName = fileInfo.get("fileName");
        String reportFileName = fileName;
        if (fileName.matches("(?i).*\\.(heic|heif)$")) {
            reportFileName = fileName.replaceFirst("(?i)\\.(heic|heif)$", ".png");
        }

        Path imagePath = storedDir.resolve(fileKey + "_" + reportFileName).normalize();
        if (!imagePath.startsWith(baseDir) || !Files.isRegularFile(imagePath)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        String contentType = Files.probeContentType(imagePath);
        if (contentType == null) {
            String lowerName = reportFileName.toLowerCase();
            if (lowerName.endsWith(".png")) {
                contentType = "image/png";
            } else if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) {
                contentType = "image/jpeg";
            } else if (lowerName.endsWith(".gif")) {
                contentType = "image/gif";
            } else {
                contentType = "application/octet-stream";
            }
        }

	        response.setHeader("Content-Disposition", "inline");
	        response.setHeader("Cache-Control", "no-store");

	        // UbiReport PDF 엔진은 JPEG의 EXIF Orientation을 적용하지 않고 원본 픽셀을 사용한다.
	        // 원본 파일은 변경하지 않고, 보고서에 전달하는 응답에만 방향을 적용해 반환한다.
	        if ("image/jpeg".equalsIgnoreCase(contentType)) {
	            int orientation = readExifOrientation(imagePath);
	            if (orientation >= 2 && orientation <= 8) {
	                BufferedImage sourceImage = ImageIO.read(imagePath.toFile());
	                if (sourceImage != null) {
	                    BufferedImage orientedImage = applyExifOrientation(sourceImage, orientation);
	                    response.setContentType("image/jpeg");
	                    writeJpeg(orientedImage, response.getOutputStream(), REPORT_JPEG_QUALITY);
	                    return;
	                }
	            }
	        }

	        response.setContentType(contentType);
	        response.setContentLengthLong(Files.size(imagePath));
	        Files.copy(imagePath, response.getOutputStream());
	    }

	    private int readExifOrientation(Path imagePath) throws IOException {
	        try (DataInputStream input = new DataInputStream(
	                new BufferedInputStream(Files.newInputStream(imagePath)))) {
	            if (input.readUnsignedShort() != 0xFFD8) {
	                return 1;
	            }

	            while (true) {
	                int markerPrefix;
	                do {
	                    markerPrefix = input.readUnsignedByte();
	                } while (markerPrefix != 0xFF);

	                int marker;
	                do {
	                    marker = input.readUnsignedByte();
	                } while (marker == 0xFF);

	                if (marker == 0xD9 || marker == 0xDA) {
	                    return 1;
	                }
	                if (marker == 0x01 || (marker >= 0xD0 && marker <= 0xD7)) {
	                    continue;
	                }

	                int segmentLength = input.readUnsignedShort();
	                if (segmentLength < 2) {
	                    return 1;
	                }
	                int dataLength = segmentLength - 2;

	                if (marker == 0xE1) {
	                    byte[] app1Data = new byte[dataLength];
	                    input.readFully(app1Data);
	                    int orientation = parseExifOrientation(app1Data);
	                    if (orientation != 1) {
	                        return orientation;
	                    }
	                } else {
	                    skipFully(input, dataLength);
	                }
	            }
	        } catch (EOFException e) {
	            return 1;
	        }
	    }

	    private int parseExifOrientation(byte[] data) {
	        if (data.length < 14
	                || data[0] != 'E' || data[1] != 'x' || data[2] != 'i' || data[3] != 'f'
	                || data[4] != 0 || data[5] != 0) {
	            return 1;
	        }

	        int tiffStart = 6;
	        boolean littleEndian;
	        if (data[tiffStart] == 'I' && data[tiffStart + 1] == 'I') {
	            littleEndian = true;
	        } else if (data[tiffStart] == 'M' && data[tiffStart + 1] == 'M') {
	            littleEndian = false;
	        } else {
	            return 1;
	        }

	        if (readUnsignedShort(data, tiffStart + 2, littleEndian) != 42) {
	            return 1;
	        }

	        long ifdOffset = readUnsignedInt(data, tiffStart + 4, littleEndian);
	        long ifdPositionLong = tiffStart + ifdOffset;
	        if (ifdPositionLong < 0 || ifdPositionLong + 2 > data.length) {
	            return 1;
	        }
	        int ifdPosition = (int) ifdPositionLong;
	        int entryCount = readUnsignedShort(data, ifdPosition, littleEndian);

	        for (int i = 0; i < entryCount; i++) {
	            int entryPosition = ifdPosition + 2 + (i * 12);
	            if (entryPosition < 0 || entryPosition + 12 > data.length) {
	                return 1;
	            }

	            int tag = readUnsignedShort(data, entryPosition, littleEndian);
	            if (tag == 0x0112) {
	                int type = readUnsignedShort(data, entryPosition + 2, littleEndian);
	                long count = readUnsignedInt(data, entryPosition + 4, littleEndian);
	                if (type == 3 && count >= 1) {
	                    int orientation = readUnsignedShort(data, entryPosition + 8, littleEndian);
	                    return orientation >= 1 && orientation <= 8 ? orientation : 1;
	                }
	                return 1;
	            }
	        }

	        return 1;
	    }

	    private int readUnsignedShort(byte[] data, int offset, boolean littleEndian) {
	        if (offset < 0 || offset + 2 > data.length) {
	            return 0;
	        }
	        int first = data[offset] & 0xFF;
	        int second = data[offset + 1] & 0xFF;
	        return littleEndian ? first | (second << 8) : (first << 8) | second;
	    }

	    private long readUnsignedInt(byte[] data, int offset, boolean littleEndian) {
	        if (offset < 0 || offset + 4 > data.length) {
	            return -1;
	        }
	        long first = data[offset] & 0xFFL;
	        long second = data[offset + 1] & 0xFFL;
	        long third = data[offset + 2] & 0xFFL;
	        long fourth = data[offset + 3] & 0xFFL;
	        return littleEndian
	                ? first | (second << 8) | (third << 16) | (fourth << 24)
	                : (first << 24) | (second << 16) | (third << 8) | fourth;
	    }

	    private void skipFully(InputStream input, int length) throws IOException {
	        int remaining = length;
	        while (remaining > 0) {
	            long skipped = input.skip(remaining);
	            if (skipped > 0) {
	                remaining -= (int) skipped;
	            } else if (input.read() == -1) {
	                throw new EOFException();
	            } else {
	                remaining--;
	            }
	        }
	    }

	    private BufferedImage applyExifOrientation(BufferedImage source, int orientation) {
	        int width = source.getWidth();
	        int height = source.getHeight();
	        boolean swapDimensions = orientation >= 5 && orientation <= 8;
	        int orientedWidth = swapDimensions ? height : width;
	        int orientedHeight = swapDimensions ? width : height;
	        double scale = Math.min(1.0,
	                (double) REPORT_IMAGE_MAX_LENGTH / Math.max(orientedWidth, orientedHeight));
	        int targetWidth = Math.max(1, (int) Math.round(orientedWidth * scale));
	        int targetHeight = Math.max(1, (int) Math.round(orientedHeight * scale));

	        int imageType = source.getColorModel().hasAlpha()
	                ? BufferedImage.TYPE_INT_ARGB
	                : BufferedImage.TYPE_INT_RGB;
	        BufferedImage target = new BufferedImage(targetWidth, targetHeight, imageType);
	        AffineTransform transform = new AffineTransform();

	        switch (orientation) {
	        case 2:
	            transform.scale(-1.0, 1.0);
	            transform.translate(-width, 0);
	            break;
	        case 3:
	            transform.translate(width, height);
	            transform.rotate(Math.PI);
	            break;
	        case 4:
	            transform.scale(1.0, -1.0);
	            transform.translate(0, -height);
	            break;
	        case 5:
	            transform.rotate(-Math.PI / 2.0);
	            transform.scale(-1.0, 1.0);
	            break;
	        case 6:
	            transform.translate(height, 0);
	            transform.rotate(Math.PI / 2.0);
	            break;
	        case 7:
	            transform.scale(-1.0, 1.0);
	            transform.translate(-height, 0);
	            transform.translate(0, width);
	            transform.rotate(3.0 * Math.PI / 2.0);
	            break;
	        case 8:
	            transform.translate(0, width);
	            transform.rotate(3.0 * Math.PI / 2.0);
	            break;
	        default:
	            return source;
	        }

	        Graphics2D graphics = target.createGraphics();
	        try {
	            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
	                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);
	            graphics.setRenderingHint(RenderingHints.KEY_RENDERING,
	                    RenderingHints.VALUE_RENDER_QUALITY);
	            AffineTransform outputTransform = AffineTransform.getScaleInstance(scale, scale);
	            outputTransform.concatenate(transform);
	            graphics.drawImage(source, outputTransform, null);
	        } finally {
	            graphics.dispose();
	        }
	        return target;
	    }

	    private void writeJpeg(BufferedImage image, OutputStream output, float quality) throws IOException {
	        java.util.Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
	        if (!writers.hasNext()) {
	            throw new IOException("JPEG 이미지 인코더를 찾을 수 없습니다.");
	        }

	        ImageWriter writer = writers.next();
	        try (ImageOutputStream imageOutput = ImageIO.createImageOutputStream(output)) {
	            writer.setOutput(imageOutput);
	            ImageWriteParam writeParam = writer.getDefaultWriteParam();
	            if (writeParam.canWriteCompressed()) {
	                writeParam.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
	                writeParam.setCompressionQuality(quality);
	            }
	            writer.write(null, new IIOImage(image, null, null), writeParam);
	            imageOutput.flush();
	        } finally {
	            writer.dispose();
	        }
	    }
    
	@GetMapping(value="/excelDownload")
	public void excelDownload(@RequestParam String fileName, HttpServletRequest request, HttpServletResponse response) throws Exception {
		
		BufferedInputStream bis = null;
		ServletOutputStream sos = null;
		String filePath = "C:\\upload\\";
		try{
			File file = new File(filePath+fileName);
			response.setContentType("application/octet-stream; charset=UTF-8");
			response.setContentLength((int)file.length());
			cm08Svc.setDisposition(request, response, fileName);

			OutputStream out = response.getOutputStream();
	        FileInputStream fis = null;
	         
	        try {
	            fis = new FileInputStream(file);
	            FileCopyUtils.copy(fis, out);
	        } catch (Exception e) {
	            e.printStackTrace();
	        } finally {
	            if (fis != null) { try { fis.close(); } catch (Exception e2) {}}
	            if (out != null) { try { out.close(); } catch (Exception e2) {}}
	        }
	        out.flush();
	        
		} catch(IOException e){
			e.printStackTrace();
		} finally{
			if(bis != null)
				bis.close();
			if(sos != null)
				sos.close();
		}
	}


    //카테고리별 파일정보 리스트 조회
    @PostMapping("/selectTreeFileList")
    public String selectTreeFileList(@RequestBody Map<String, String> param, ModelMap model) {
    	int totalCnt = cm08Svc.selectTreeFileCount(param);
		PaginationInfo paginationInfo = new PaginationInfo(param, totalCnt);
    	model.addAttribute("paginationInfo", paginationInfo);
    	
		List<Map<String, String>> fileList = cm08Svc.selectTreeFileList(param);
		if (fileList == null) {
			fileList = Collections.emptyList();
		}
		model.addAttribute("fileList", fileList);
        return "jsonView";
    }
    
    @PostMapping("/selectMByTargetForPopup")
    public String selectMByTargetForPopup(@RequestBody Map<String, String> param, ModelMap model) {
    	Map<String, String> result = cm08Svc.selectMByTargetForPopup(param);
    	model.addAttribute("result", result);
        return "jsonView";
    }
	@PostMapping("/selectTreeFileModule")
	public String selectTreeFileModule(@RequestBody Map<String, String> param, ModelMap model) {
		int totalCnt = cm08Svc.selectTreeFileCount(param);
		PaginationInfo paginationInfo = new PaginationInfo(param, totalCnt);
		model.addAttribute("paginationInfo", paginationInfo);

		List<Map<String, String>> fileList = cm08Svc.selectTreeFileModule(param);
		if (fileList == null) {
			fileList = Collections.emptyList();
		}
		model.addAttribute("fileList", fileList);
		return "jsonView";
	}



	
	@PostMapping(value = "/selectConfirmCount")
	public String selectConfirmCount(@RequestBody Map<String, String> paramMap, ModelMap model) {
		int result = cm08Svc.selectConfirmCount(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	@PostMapping(value = "/moveFile")
	public String moveFile(@RequestBody Map<String, String> paramMap, ModelMap model) {
    	//-----------------------------------------------
    	//parameter 정보
    	//  fileKey : 이동하고자 하는 파일 일련번호
    	//  userId  : 이동 작업을 실행하는 사용자 ID
    	//  comonCd : 이동하고자 하는 타겟 디렉토리정보가 담겨져 있음 (To Dir), from Dir은 fileKey의 Data정보에서 확인
    	//-----------------------------------------------

    	//이동하고자 하는 타겟 디렉토리 권한 체크
    	Map<String, String> authInfo = cm15Svc.selectFileAuthInfo(paramMap);
    	if ("Y".equals(authInfo.get("fileUpdate")))  { //"Y" = 이동 작업 권한 있음
			//해당 디렉토리 자료이동 권한이 있어야 작업 가능    	
	    	Map<String, String> tempParam = new HashMap<String, String>();
	    	tempParam.putAll(paramMap);
	    	tempParam.put("jobType", "fileUpdate");
	    	try {
	    		//이동하고자 하는 타겟 디렉토리
	    		Map<String, String> fileInfo = cm08Svc.selectFileInfoUser(tempParam);
	        	if (null != fileInfo.get("fileName"))  {
					cm08Svc.moveFile(paramMap);
			    	model.addAttribute("resultCode", 200);
			    	model.addAttribute("resultMessage", messageUtils.getMessage("move"));
	        	} else {
		    		model.addAttribute("resultCode", 500);
		    		model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
	        	}		    	
			}catch(Exception e) {
				model.addAttribute("resultCode", 900);
	    		model.addAttribute("resultMessage", messageUtils.getMessage("noFileUpdate"));
			}
    	} else {
    		model.addAttribute("resultCode", 900);
    		model.addAttribute("resultMessage", messageUtils.getMessage("noFileUpdate"));
    	}		
    	
    	return "jsonView";
    }
		
    @DeleteMapping(value = "/deleteFileCall")
    public String deleteFileCall(@RequestBody Map<String, String> paramMap, ModelMap model) throws Exception {
		try {
	    	int result = cm08Svc.deleteFileCall(paramMap);
	    	model.addAttribute("deleteCount", result);
	    	model.addAttribute("resultCode", 200);
	    	model.addAttribute("resultMessage", messageUtils.getMessage("delete"));
		}catch(Exception e) {
			model.addAttribute("resultCode", 500);
    		model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
		}
    	return "jsonView";
    }
    
    @DeleteMapping(value = "/deleteFileCallAuth")
    public String deleteFileCallAuth(@RequestBody Map<String, String> paramMap, ModelMap model) throws Exception {
    	//-----------------------------------------------
    	//parameter 정보
    	//  fileKey : 이동하고자 하는 파일 일련번호
    	//  userId  : 이동 작업을 실행하는 사용자 ID
    	//-----------------------------------------------		
	   	//해당 디렉토리 삭제 권한이 있어야 작업 가능    	
    	Map<String, String> tempParam = new HashMap<String, String>();
    	tempParam.putAll(paramMap);
    	tempParam.put("jobType", "fileDelete");
    	try {
    		Map<String, String> fileInfo = cm08Svc.selectFileInfoUser(tempParam);
        	if (null != fileInfo.get("fileName"))  {
	    		int result = cm08Svc.deleteFileCall(paramMap);
	    		model.addAttribute("deleteCount", result);
	    		model.addAttribute("resultCode", 200);
	    		model.addAttribute("resultMessage", messageUtils.getMessage("delete"));
        	} else {
	    		model.addAttribute("resultCode", 500);
	    		model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
        	}
    	}catch(Exception e) {
    		model.addAttribute("resultCode", 900);
    		model.addAttribute("resultMessage", messageUtils.getMessage("noFileDelete"));
    	}
    	return "jsonView";
    }

	@PostMapping(value = "/fileUpload")
    public String fileUpload(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) throws Exception {
  		try {
  			if (cm08Svc.fileUpload(paramMap, mRequest) != 0 ) {
  				model.addAttribute("resultCode", 200);
  				model.addAttribute("resultMessage", messageUtils.getMessage("insert"));
  			} else {
  				model.addAttribute("resultCode", 500);
  				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
  			};
  		}catch(Exception e){
  			model.addAttribute("resultCode", 900);
  			model.addAttribute("resultMessage", e.getMessage());
  		}
  		return "jsonView";
    }

	@PostMapping(value = "/checkMenuAuthority")
	public String checkMenuAuthority(@RequestBody Map<String, String> paramMap, ModelMap model) {
		String userId = paramMap.get("userId");
		String menuId = paramMap.get("menuId");
		
		boolean hasAuth = cm08Svc.checkMenuAuthority(userId, menuId);
		
		model.addAttribute("hasAuth", hasAuth ? "Y" : "N");
		model.addAttribute("resultCode", 200);
		return "jsonView";
	}
    
}
