package com.dksys.biz.user.cr.cr50;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import com.dksys.biz.cmn.vo.PaginationInfo;
import com.dksys.biz.admin.cm.cm08.service.CM08Svc;
import com.dksys.biz.user.cr.cr50.service.CR50Svc;
import com.dksys.biz.util.MessageUtils;
import java.util.HashMap;

@Controller
@RequestMapping("/user/cr/cr50")
public class CR50Ctr {
    
    private Logger logger = LoggerFactory.getLogger(CR50Ctr.class);

    @Autowired
    MessageUtils messageUtils;

    @Autowired
    CR50Svc cr50Svc;
    
    @Autowired
    CM08Svc cm08Svc;
    

    
    @PostMapping(value = "/selectPfuList") 
    public String selectPfuList(@RequestBody Map<String, String> paramMap, ModelMap model) {
        int totalCnt = cr50Svc.selectPfuListCount(paramMap);
        PaginationInfo paginationInfo = new PaginationInfo(paramMap, totalCnt);
        model.addAttribute("paginationInfo", paginationInfo);

        List<Map<String, String>> resultList = cr50Svc.selectPfuList(paramMap);
        model.addAttribute("resultList", resultList);
        return "jsonView";
    }
    
    @PostMapping(value = "/selectPFUAreaItemList") 
    public String selectPFUAreaItemList(@RequestBody Map<String, String> paramMap, ModelMap model) {
        List<Map<String, String>> result = cr50Svc.selectPFUAreaItemList(paramMap);
        model.addAttribute("result", result);

        return "jsonView";
    }
    
    @PostMapping(value = "/selectPFUAreaRetriveList") 
    public String selectPFUAreaRetriveList(@RequestBody Map<String, String> paramMap, ModelMap model) {
        List<Map<String, String>> result = cr50Svc.selectPFUAreaRetriveList(paramMap);
        model.addAttribute("result", result);

        return "jsonView";
    }
    
    @PostMapping(value = "/selectPFUChangedList") 
    public String selectPFUChangedList(@RequestBody Map<String, String> paramMap, ModelMap model) {
        List<Map<String, String>> result = cr50Svc.selectPFUChangedList(paramMap);
        model.addAttribute("result", result);

        return "jsonView";
    }


    @PostMapping(value = "/selectPfuIsThereListCount") 
    public String selectPfuIsThereListCount(@RequestBody Map<String, String> paramMap, ModelMap model) {
        int totalCnt = cr50Svc.selectPfuIsThereListCount(paramMap);
        model.addAttribute("resultList", totalCnt);
        return "jsonView";
    }
    
    
    @PostMapping(value = "/selectStdPfuClobInfo") 
    public String selectStdPfuClobInfo(@RequestBody Map<String, String> paramMap, ModelMap model) {
        List<Map<String, String>> resultImg = cr50Svc.selectStdPfuClobInfo(paramMap);
        model.addAttribute("resultImg", resultImg);

        return "jsonView";
    }
    
    // salesCd 정보 조회
    @PostMapping(value = "/selectSalesCdInfo")
    public String selectSalesCdInfo(@RequestBody Map<String, String> paramMap, ModelMap model) {
        Map<String, String> result = cr50Svc.selectSalesCdInfo(paramMap);
        model.addAttribute("result", result);

//      String pfuCode = result.get("pfuCode");
//      paramMap.put("prdtDiv", pfuCode);
//      List<Map<String, String>> resultImg = cr50Svc.selectStdPfuClobInfo(paramMap);
//      model.addAttribute("resultImg", resultImg);
      return "jsonView";
    }


    // PFU 정보 조회
    @PostMapping(value = "/selectPfuInfo")
    public String selectPfuInfo(@RequestBody Map<String, String> paramMap, ModelMap model) {
      Map<String, String> result = cr50Svc.selectPfuInfo(paramMap);
      model.addAttribute("result", result);
      return "jsonView";
    }

    @PostMapping(value = "/selectPfuInfoSalesCdList")
    public String selectPfuInfoSalesCdList(@RequestBody Map<String, String> paramMap, ModelMap model) {
        List<Map<String, String>> result = cr50Svc.selectPfuInfoSalesCdList(paramMap);
        model.addAttribute("result", result);

        return "jsonView";
    }

    // PFU 정보 조회
//    @PostMapping(value = "/selectPfuClobInfo")
//    public String selectPfuClobInfo(@RequestBody Map<String, String> paramMap, ModelMap model) {
//      Map<String, String> resultClob = cr50Svc.selectPfuClobInfo(paramMap);
//      model.addAttribute("resultClob", resultClob);
//      return "jsonView";
//    }



    private Map<String, String> buildPfuReportParam(Map<String, String> paramMap) {
        Map<String, String> reportParam = new HashMap<>(paramMap);
        reportParam.put("file", "CR5001M01.jrf");
        reportParam.put("fileTrgtTyp", "CR5001P01");
        reportParam.put("comonCd", "FITR0202"); // 영업-PFU최종 폴더
        reportParam.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
        reportParam.put("exportFileName", "PFU_" + paramMap.get("ordrsNo") + "_" + paramMap.get("fileTrgtKey") + ".pdf");

        String arg = "coCd#" + paramMap.get("coCd")
                   + "#partNo#" + "B"
                   + "#pfuNo#" + paramMap.get("fileTrgtKey")
                   + "#fromSalesCd#" + paramMap.get("fromSalesCd")
                   + "#ordrsNo#" + paramMap.get("ordrsNo")
                   + "#userId#" + paramMap.get("userId")
                   + "#";
        reportParam.put("arg", arg);
        return reportParam;
    }

    private boolean hasExistingPfuPdf(Map<String, String> paramMap) {
        String expectedName = "PFU_" + paramMap.get("ordrsNo") + "_" + paramMap.get("fileTrgtKey") + ".pdf";
        Map<String, String> listParam = new HashMap<>();
        listParam.put("coCd", paramMap.get("coCd"));
        listParam.put("fileTrgtTyp", "CR5001P01");
        listParam.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
        listParam.put("userId", paramMap.get("userId"));
        List<Map<String, String>> fileList = cm08Svc.selectFileList(listParam);
        if (fileList == null) {
            return false;
        }
        for (Map<String, String> file : fileList) {
            String fName = file.get("fileName");
            if (expectedName.equals(fName)) {
                return true;
            }
        }
        return false;
    }

    private void cleanupOldPfuPdfFiles(Map<String, String> paramMap, int keepFileKey) {
        String expectedName = "PFU_" + paramMap.get("ordrsNo") + "_" + paramMap.get("fileTrgtKey") + ".pdf";
        Map<String, String> deleteParam = new HashMap<>();
        deleteParam.put("coCd", paramMap.get("coCd"));
        deleteParam.put("fileTrgtTyp", "CR5001P01");
        deleteParam.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
        deleteParam.put("userId", paramMap.get("userId"));
        List<Map<String, String>> fileList = cm08Svc.selectFileList(deleteParam);
        if (fileList == null) {
            return;
        }
        for (Map<String, String> file : fileList) {
            String fKey = String.valueOf(file.get("fileKey"));
            String fName = file.get("fileName");
            if (expectedName.equals(fName) && !fKey.equals(String.valueOf(keepFileKey))) {
                cm08Svc.deleteFile(fKey);
            }
        }
    }

    @PostMapping(value = "/insertPfu")
    public String insertPfu(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) throws Exception {
        boolean dataInserted = false;
        Integer newPdfFileKey = null;
        try {
            // 1. 첨부파일 권한 선검증 (실패 시 DB 반영 전 중단)
            cr50Svc.validatePfuFileAuth(paramMap, false);

            // 2. PFU 본문/상세 DB 반영 (UbiReport가 별도 DB 커넥션으로 신규 데이터를 읽을 수 있도록 커밋)
            if (cr50Svc.insertPfuDataOnly(paramMap) == 0) {
                model.addAttribute("resultCode", 500);
                model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
                return "jsonView";
            }
            dataInserted = true;

            // 3. PDF 생성 및 서버 저장 (실패 시 예외 전파 -> 전체 보상 롤백)
            Map<String, String> reportParam = buildPfuReportParam(paramMap);
            newPdfFileKey = cm08Svc.saveUbiReport(reportParam);

            // 4. 첨부파일 업로드 및 결재/공유 저장
            cr50Svc.finalizePfuPostSave(paramMap, mRequest, false);

            // 5. 중복 구버전 PDF 정리
            cleanupOldPfuPdfFiles(paramMap, newPdfFileKey);

            model.addAttribute("resultCode", 200);
            model.addAttribute("resultMessage", messageUtils.getMessage("insert"));
            model.addAttribute("fileTrgtKey", paramMap.get("fileTrgtKey"));
            model.addAttribute("reportResultCode", 200);
            model.addAttribute("reportResultMessage", "리포트가 서버에 성공적으로 저장되었습니다.");
        } catch (Exception e) {
            logger.error("insertPfu 오류 발생 - 보상 롤백 수행", e);
            if (newPdfFileKey != null) {
                try {
                    cm08Svc.deleteFile(String.valueOf(newPdfFileKey));
                } catch (Exception ex) {
                    logger.error("insertPfu 롤백 중 생성된 PDF 삭제 실패: fileKey={}", newPdfFileKey, ex);
                }
            }
            if (dataInserted) {
                try {
                    cr50Svc.rollbackInsertedPfu(paramMap);
                } catch (Exception ex) {
                    logger.error("insertPfu 보상 롤백 실패: fileTrgtKey={}", paramMap.get("fileTrgtKey"), ex);
                }
            }
            model.addAttribute("resultCode", dataInserted ? 500 : 900);
            model.addAttribute("reportResultCode", 500);
            if (e.getCause() instanceof SQLException) {
                model.addAttribute("resultDBError", ((SQLException) e.getCause()).getSQLState());
            }
            String errMsg = e.getMessage();
            if (errMsg == null || errMsg.trim().isEmpty()) {
                errMsg = e.toString();
            }
            model.addAttribute("resultMessage", dataInserted
                    ? "PFU 리포트(PDF) 생성/저장 중 오류가 발생하여 등록이 취소(롤백)되었습니다.\n(" + errMsg + ")"
                    : errMsg);
        }
        return "jsonView";
    }

    @PostMapping(value = "/updatePfu")
    public String updatePfu(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) throws Exception {
        Map<String, Object> snapshot = null;
        boolean dataUpdated = false;
        Integer newPdfFileKey = null;
        try {
            // 1. 첨부파일 업로드/삭제 권한 선검증
            cr50Svc.validatePfuFileAuth(paramMap, true);

            // 2. 수정 전 스냅샷 확보 및 PFU 내용 변경 여부 판정
            snapshot = cr50Svc.capturePfuSnapshot(paramMap);
            boolean contentChanged = cr50Svc.hasPfuReportContentChanged(snapshot, paramMap);
            boolean hasExistingPdf = hasExistingPfuPdf(paramMap);
            boolean needPdfRegen = contentChanged || !hasExistingPdf;

            // 3. PFU 본문/상세 변경사항이 있을 때만 마스터/상세 갱신 (UbiReport 조회용 커밋)
            if (contentChanged) {
                if (cr50Svc.updatePfuDataOnly(paramMap) == 0) {
                    model.addAttribute("resultCode", 500);
                    model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
                    return "jsonView";
                }
                dataUpdated = true;
            }

            // 4. PFU 내용이 변경되었거나 기존 PDF가 없는 경우에만 PDF 재생성 (실패 시 스냅샷 원복)
            if (needPdfRegen) {
                Map<String, String> reportParam = buildPfuReportParam(paramMap);
                newPdfFileKey = cm08Svc.saveUbiReport(reportParam);
            }

            // 5. 첨부파일 업로드/삭제 및 결재/공유 저장
            cr50Svc.finalizePfuPostSave(paramMap, mRequest, true);

            // 6. 새 PDF 생성 시 이전 동일 파일명 PDF 정리
            if (newPdfFileKey != null) {
                cleanupOldPfuPdfFiles(paramMap, newPdfFileKey);
            }

            model.addAttribute("resultCode", 200);
            model.addAttribute("resultMessage", messageUtils.getMessage("update"));
            model.addAttribute("reportResultCode", 200);
            model.addAttribute("reportSkipped", !needPdfRegen);
            model.addAttribute("reportResultMessage", needPdfRegen
                    ? "리포트가 서버에 성공적으로 저장되었습니다."
                    : "PFU 내용 변경사항이 없어 기존 PDF를 유지했습니다.");
        } catch (Exception e) {
            logger.error("updatePfu 오류 발생 - 보상 롤백 수행", e);
            if (newPdfFileKey != null) {
                try {
                    cm08Svc.deleteFile(String.valueOf(newPdfFileKey));
                } catch (Exception ex) {
                    logger.error("updatePfu 롤백 중 생성된 PDF 삭제 실패: fileKey={}", newPdfFileKey, ex);
                }
            }
            if (dataUpdated && snapshot != null) {
                try {
                    cr50Svc.restorePfuSnapshot(snapshot);
                } catch (Exception ex) {
                    logger.error("updatePfu 스냅샷 원복 실패: fileTrgtKey={}", paramMap.get("fileTrgtKey"), ex);
                }
            }
            model.addAttribute("resultCode", dataUpdated ? 500 : 900);
            model.addAttribute("reportResultCode", 500);
            String message = e.getMessage();
            if (message == null || message.trim().isEmpty()) {
                message = e.toString();
            }
            model.addAttribute("resultMessage", dataUpdated
                    ? "PFU 리포트(PDF) 생성/저장 중 오류가 발생하여 수정이 취소(롤백)되었습니다.\n(" + message + ")"
                    : message);
        }
        return "jsonView";
    }

    @PutMapping(value = "/deletePfuNo")
    public String deletePfuNo(@RequestBody Map<String, String> paramMap, ModelMap model) throws Exception {
        try {
            if (cr50Svc.deletePfuNo(paramMap) != 0) {
                model.addAttribute("resultCode", 200);
                model.addAttribute("resultMessage", messageUtils.getMessage("delete"));
            } else {
                model.addAttribute("resultCode", 500);
                model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
            }
            ;
        } catch (Exception e) {
            model.addAttribute("resultCode", 900);
            model.addAttribute("resultMessage", e.getMessage());
        }
        return "jsonView";
    }



    @PostMapping(value = "/copy_cr50")
    public String copy_cr50(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) throws Exception {
        try {
            if (cr50Svc.copy_cr50(paramMap, mRequest) != 0) {
                model.addAttribute("resultCode", 200);
                model.addAttribute("resultMessage", messageUtils.getMessage("update"));
            } else {
                model.addAttribute("resultCode", 500);
                model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
            }
            ;
        } catch (Exception e) {
            model.addAttribute("resultCode", 900);
            model.addAttribute("resultMessage", e.getMessage());
        }
        return "jsonView";
    }

    
    @PostMapping(value = "/selectPfuCopyTargetList") 
    public String selectPfuCopyTargetList(@RequestBody Map<String, String> paramMap, ModelMap model) {
        int totalCnt = cr50Svc.selectPfuCopyTargetListCount(paramMap);
        PaginationInfo paginationInfo = new PaginationInfo(paramMap, totalCnt);
        model.addAttribute("paginationInfo", paginationInfo);

        List<Map<String, String>> resultList = cr50Svc.selectPfuCopyTargetList(paramMap);
        model.addAttribute("resultList", resultList);
        return "jsonView";
    }

    @PostMapping(value = "/selectTagetSalesCodeList")
    public String selectTagetSalesCodeList(@RequestBody Map<String, String> paramMap, ModelMap model) {
        List<Map<String, String>> result = cr50Svc.selectTagetSalesCodeList(paramMap);
        model.addAttribute("result", result);
        return "jsonView";
    }

    @PostMapping(value = "/selectPfuReferenceTargetList")
    public String selectPfuReferenceTargetList(@RequestBody Map<String, String> paramMap, ModelMap model) {
        int totalCnt = cr50Svc.selectPfuReferenceTargetListCount(paramMap);
        PaginationInfo paginationInfo = new PaginationInfo(paramMap, totalCnt);
        model.addAttribute("paginationInfo", paginationInfo);
        List<Map<String, String>> resultList = cr50Svc.selectPfuReferenceTargetList(paramMap);
        model.addAttribute("resultList", resultList);
        return "jsonView";
    }

    @PostMapping(value = "/selectIssueReferenceList")
    public String selectIssueReferenceList(@RequestBody Map<String, String> paramMap, ModelMap model) {
        List<Map<String, String>> result = cr50Svc.selectIssueReferenceList(paramMap);
        model.addAttribute("result", result);
        return "jsonView";
    }

    @PostMapping(value = "/selectImprovementReferenceList")
    public String selectImprovementReferenceList(@RequestBody Map<String, String> paramMap, ModelMap model) {
        List<Map<String, String>> result = cr50Svc.selectImprovementReferenceList(paramMap);
        model.addAttribute("result", result);
        return "jsonView";
    }

    @PutMapping(value = "/updatePfuVersionUpProcess")
    public String updatePfuVersionUpProcess(@RequestBody Map<String, String> paramMap, ModelMap model) throws Exception {
        try {
            paramMap.put("fileTrgtKey", paramMap.get("pfuNo"));
            if (cr50Svc.updatePfuVersionUpProcess(paramMap) != 0) {
                Map<String, String> result = cr50Svc.selectPfuInfo(paramMap);
                model.addAttribute("result", result);
                
                model.addAttribute("resultCode", 200);
                model.addAttribute("resultMessage", messageUtils.getMessage("save"));
            } else {
                model.addAttribute("resultCode", 500);
                model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
            }
            ;
        } catch (Exception e) {
            model.addAttribute("resultCode", 900);
            model.addAttribute("resultMessage", e.getMessage());
        }
        return "jsonView";
    }

}