package com.dksys.biz.user.cr.cr50.service.impl;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import com.dksys.biz.admin.cm.cm08.service.CM08Svc;
import com.dksys.biz.admin.cm.cm15.service.CM15Svc;
import com.dksys.biz.user.cr.cr50.mapper.CR50Mapper;
import com.dksys.biz.user.cr.cr50.service.CR50Svc;
import com.dksys.biz.user.qm.qm01.mapper.QM01Mapper;
import com.dksys.biz.user.wb.wb20.mapper.WB20Mapper;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

@Service
@Transactional(rollbackFor = Exception.class)
public class CR50SvcImpl implements CR50Svc {

    private static final Logger logger = LoggerFactory.getLogger(CR50SvcImpl.class);

    @Autowired
    CR50Mapper cr50Mapper;

    @Autowired
    QM01Mapper QM01Mapper;
    
    @Autowired
    WB20Mapper wb20Mapper;

    @Autowired
    CM15Svc cm15Svc;

    @Autowired
    CM08Svc cm08Svc;
    
    @Override
    public int selectPfuListCount(Map<String, String> paramMap) {
        return cr50Mapper.selectPfuListCount(paramMap);
    }

    @Override
    public List<Map<String, String>> selectPfuList(Map<String, String> paramMap) {
        return cr50Mapper.selectPfuList(paramMap);
    }
    
    @Override
    public List<Map<String, String>> selectPFUAreaItemList(Map<String, String> paramMap) {
        List<Map<String, String>> result = cr50Mapper.selectPFUAreaItemList(paramMap);
        return result;
    }

    @Override
    public List<Map<String, String>> selectPFUAreaRetriveList(Map<String, String> paramMap) {
        return cr50Mapper.selectPFUAreaRetriveList(paramMap);
    }

    @Override
    public List<Map<String, String>> selectPFUChangedList(Map<String, String> paramMap) {
        return cr50Mapper.selectPFUChangedList(paramMap);
    }

    @Override
    public Map<String, String> selectSalesCdInfo(Map<String, String> paramMap) {
        Map<String, String> result = cr50Mapper.selectSalesCdInfo(paramMap);
        return result;
    }

    @Override
    public Map<String, String> selectPfuInfo(Map<String, String> paramMap) {
        return cr50Mapper.selectPfuInfo(paramMap);
    }

    @Override
    public List<Map<String, String>> selectPfuInfoSalesCdList(Map<String, String> paramMap) {
        return cr50Mapper.selectPfuInfoSalesCdList(paramMap);
    }

//  @Override
//  public Map<String, String> selectPfuClobInfo(Map<String, String> paramMap) {
//      return cr50Mapper.selectPfuClobInfo(paramMap);
//  }

    @Override
    public List<Map<String, String>> selectStdPfuClobInfo(Map<String, String> paramMap) {
        return cr50Mapper.selectStdPfuClobInfo(paramMap);
    }

    @Override
    public int insertPfu(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
        Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
        Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
        }.getType();

        // ---------------------------------------------------------------
        // 첨부 화일 처리 권한체크 시작 -->파일 업로드, 삭제 권한 없으면 Exception 처리 됨
        // 필수값 : jobType, userId, comonCd
        // ---------------------------------------------------------------
        List<Map<String, String>> uploadFileList = gsonDtl.fromJson(paramMap.get("uploadFileArr"), dtlMap);
        if (uploadFileList.size() > 0) {
            // 접근 권한 없으면 Exception 발생
            paramMap.put("jobType", "fileUp");
            cm15Svc.selectFileAuthCheck(paramMap);
        }
        // ---------------------------------------------------------------
        // 첨부 화일 권한체크 끝
        // ---------------------------------------------------------------
        int result = cr50Mapper.insertPfu(paramMap);
        String newPfuSeq = paramMap.get("fileTrgtKey");

        String sysCreateDttm = cr50Mapper.selectSystemCreateDttm(paramMap);
        int newSeq = 0;
        for (int i = 1; i <= 6; i++) {
            // a01ListRow, a02ListRow, a03ListRow, a04ListRow를 동적으로 가져옵니다.
            String key = "a0" + i + "ListRow"; // "a01ListRow", "a02ListRow", ...
            List<Map<String, String>> aListArr = gsonDtl.fromJson(paramMap.get(key), dtlMap);

            // 정보 저장
            if (aListArr != null && !aListArr.isEmpty()) {
                for (Map<String, String> detailMap : aListArr) {
                    detailMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));

                    newSeq += 1;
                    detailMap.put("pfuSeq", Integer.toString(newSeq));
                    detailMap.put("sortNo", Integer.toString(newSeq));

                    String area = detailMap.get("partDiv");
                    String resultString = area + String.format("%02d", newSeq);
                    detailMap.put("partId", resultString);

                    detailMap.put("creatId", paramMap.get("userId"));
                    detailMap.put("creatDttm", sysCreateDttm);
                    detailMap.put("creatPgm", paramMap.get("pgmId"));
                    detailMap.put("udtId", "");
                    detailMap.put("udtDttm", "");
                    detailMap.put("udtPgm", "");

                    result += cr50Mapper.insertPfuArea(detailMap);
                }
            }
        }

        // SalesCd ListRow를 가져옵니다.
        List<Map<String, String>> salesCdListArr = gsonDtl.fromJson(paramMap.get("salesCdListRow"), dtlMap);

        // 정보 저장
        if (salesCdListArr != null && !salesCdListArr.isEmpty()) {
            for (Map<String, String> detailMap : salesCdListArr) {
                detailMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
                detailMap.put("creatId", paramMap.get("userId"));
                detailMap.put("creatDttm", sysCreateDttm);
                detailMap.put("creatPgm", paramMap.get("pgmId"));

                result += cr50Mapper.insertPfuSalesCd(detailMap);
            }
        }
        // ---------------------------------------------------------------
        // 첨부 화일 처리 시작 (처음 등록시에는 화일 삭제할게 없음)
        // ---------------------------------------------------------------
        if (uploadFileList.size() > 0) {
            paramMap.put("fileTrgtTyp", paramMap.get("pgmId"));
            paramMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
            cm08Svc.uploadFile(paramMap, mRequest);
        }
        // ---------------------------------------------------------------
        // 첨부 화일 처리 끝
        // ---------------------------------------------------------------

        // ---------------------------------------------------------------
        // 결재처리.
        // ---------------------------------------------------------------
        String ordrsNo = paramMap.get("ordrsNo");
        String salesCd = paramMap.get("salesCd");
        String fileTrgtKey = paramMap.get("fileTrgtKey");
        String coCd = paramMap.get("coCd");
        String pgmId = paramMap.get("pgmId");
        String userId = paramMap.get("userId");


        paramMap.put("reqNo", fileTrgtKey);
        List<Map<String, String>> sharngChk = QM01Mapper.deleteWbsSharngListChk(paramMap); 
        if (!sharngChk.isEmpty()) {
            // QM01Mapper.deleteWbsSharngList(paramMap); 
            QM01Mapper.deleteApprovalList(paramMap); 
        }


        // Process sharing data
        processInformation(paramMap.get("rowSharngListArr"), "T", QM01Mapper::insertWbsSharngList, fileTrgtKey, coCd, ordrsNo, salesCd, pgmId, userId, "1");

        // Process approval data
        processInformation(paramMap.get("rowApprovalListArr"), "S", QM01Mapper::insertWbsApprovalList, fileTrgtKey, coCd, ordrsNo, salesCd, pgmId, userId, "1");

        return result;
    }

    private String createPgParam(String actionType, String fileTrgtKey, String coCd, String ordrsNo, String salesCd, String verNo) {
        return String.format("{\"actionType\":\"%s\",\"fileTrgtKey\":\"%s\",\"coCd\":\"%s\",\"ordrsNo\":\"%s\",\"salesCd\":\"%s\",\"verNo\":\"%s\"}", 
                             actionType, fileTrgtKey, coCd, ordrsNo, salesCd, verNo);
    }


    private void processInformation(String jsonData, String actionType, Consumer<Map<String, String>> insertFunction,
                                    String fileTrgtKey, String coCd, String ordrsNo, String salesCd, String pgmId, String userId, String verNo) {
        Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
        Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
        List<Map<String, String>> list = gsonDtl.fromJson(jsonData, dtlMap);
        if (list != null && !list.isEmpty()) {
            int i = 0;
            for (Map<String, String> map : list) {
//                try {
                    map.put("reqNo", fileTrgtKey);
                    map.put("salesCd", salesCd);
                    map.put("fileTrgtKey", fileTrgtKey);
                    map.put("pgmId", pgmId);
                    map.put("userId", userId);
                    map.put("usrNm", map.get("todoId"));
                    map.put("histNo", verNo);
                    map.put("todoCoCd", coCd);
                    map.put("sanCtnSn", Integer.toString(++i));
                    map.put("pgParam", createPgParam(actionType, fileTrgtKey, coCd, ordrsNo, salesCd, verNo));
                    map.put("todoTitle", fileTrgtKey + ", " + map.get("todoTitle"));
                    QM01Mapper.insertWbsSharngList(map);
//                } catch (Exception e) {
//                    System.out.println("error2: " + e.getMessage());
//                }
            }
        }
    }

    @Override
    public int updatePfu(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
//      Gson gson = new Gson();
        Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
        Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
        }.getType();

        // ---------------------------------------------------------------
        // 첨부 화일 처리 권한체크 시작 -->파일 업로드, 삭제 권한 없으면 Exception 처리 됨
        // 필수값 : jobType, userId, comonCd
        // ---------------------------------------------------------------
        HashMap<String, String> param = new HashMap<>();
        param.put("userId", paramMap.get("userId"));
        param.put("coCd", paramMap.get("coCd"));
        param.put("comonCd", paramMap.get("comonCd")); // 프로트엔드에 넘어온 화일 저장 위치 정보

        List<Map<String, String>> uploadFileList = gsonDtl.fromJson(paramMap.get("uploadFileArr"), dtlMap);
        if (uploadFileList != null && uploadFileList.size() > 0) {
            // 접근 권한 없으면 Exception 발생 (jobType, userId, comonCd 3개 필수값 필요)
            param.put("jobType", "fileUp");
            cm15Svc.selectFileAuthCheck(param);
        }
        String[] deleteFileArr = gsonDtl.fromJson(paramMap.get("deleteFileArr"), String[].class);
        List<String> deleteFileList = deleteFileArr != null ? Arrays.asList(deleteFileArr) : Collections.emptyList();
        for (String fileKey : deleteFileList) { // 삭제할 파일 하나씩 점검 필요(전체 목록에서 삭제 선택시 필요함)
            Map<String, String> fileInfo = cm08Svc.selectFileInfo(fileKey);
            if (fileInfo != null) {
                // 접근 권한 없으면 Exception 발생
                param.put("comonCd", fileInfo.get("comonCd")); // 삭제할 파일이 보관된 저장 위치 정보
                param.put("jobType", "fileDelete");
                cm15Svc.selectFileAuthCheck(param);
            }
        }
        // ---------------------------------------------------------------
        // 첨부 화일 권한체크 끝
        // ---------------------------------------------------------------

        int result = cr50Mapper.updatePfu(paramMap);

        int deleteCnt = cr50Mapper.deletePfuAreaAll(paramMap); // 동록된 사양 일괄 삭제 처리

//      List<Map<String, String>> a01ListArr = gsonDtl.fromJson(paramMap.get("a01ListRow"), dtlMap);
//      //Area01 정보 저장
//      if (a01ListArr != null && !a01ListArr.isEmpty()) {
//          for (Map<String, String> detailMap : a01ListArr) {
//                  detailMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
//                  Object indexObj = paramMap.get("__index");
//                  int tempSeq = (indexObj instanceof Integer) ? (Integer) indexObj : 0;
//                  int newSeq = tempSeq + 1;
//                  detailMap.put("pfuSeq", Integer.toString(newSeq)) ;
//                  
//                  String area = (String) paramMap.get("partDiv");
//                  String formattedSeq = String.format("%02d", tempSeq);
//                  String resultString = area + formattedSeq;
//                  detailMap.put("partId", resultString);
//                  
//                  detailMap.put("userId", paramMap.get("userId"));
//                  detailMap.put("pgmId", paramMap.get("pgmId"));
//                  
//                  result += cr50Mapper.insertPfuArea(detailMap);
//          }
//      }

        String sysCreateDttm = cr50Mapper.selectSystemCreateDttm(paramMap);
        int newSeq = 0;
        for (int i = 1; i <= 6; i++) {
            // a01ListRow, a02ListRow, a03ListRow, a04ListRow를 동적으로 가져옵니다.
            String key = "a0" + i + "ListRow"; // "a01ListRow", "a02ListRow", ...
            List<Map<String, String>> aListArr = gsonDtl.fromJson(paramMap.get(key), dtlMap);

            // 정보 저장
            if (aListArr != null && !aListArr.isEmpty()) {
                for (Map<String, String> detailMap : aListArr) {
                    detailMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));

//                  Object indexObj = detailMap.get("__index");
//                  int tempSeq = (indexObj instanceof Integer) ? (Integer) indexObj : 0;

                    newSeq += 1;
                    detailMap.put("pfuSeq", Integer.toString(newSeq));
                    detailMap.put("sortNo", Integer.toString(newSeq));

                    String area = detailMap.get("partDiv");
                    String resultString = area + String.format("%02d", newSeq);
                    detailMap.put("partId", resultString);

                    String originData = detailMap.get("originData");
                    String checkData = detailMap.get("checkData");
                    if ("I".equals(detailMap.get("updChk"))) { // 추가항목 추가항목은 신규 Insert 임.
                        detailMap.put("creatId", paramMap.get("userId"));
                        detailMap.put("creatDttm", sysCreateDttm);
                        detailMap.put("creatPgm", paramMap.get("pgmId"));
                        detailMap.put("udtId", "");
                        detailMap.put("udtPgm", "");
                        detailMap.put("udtDttm", "");
                    } else if (originData != null && originData.equals(checkData)) { // 변경 안됨
//                      detailMap.put("creatId", detailMap.get("userId"));
//                      detailMap.put("creatDttm", detailMap.get("creatDttm"));
//                      detailMap.put("creatPgm", detailMap.get("pgmId"));;
//                      detailMap.put("udtId", "");
//                      detailMap.put("udtPgm", "");
//                      detailMap.put("udtDttm", "");
                    } else { // 변경항목
                        detailMap.put("udtId", paramMap.get("userId"));
                        detailMap.put("udtPgm", paramMap.get("pgmId"));
                        detailMap.put("udtDttm", sysCreateDttm);
                    }

                    result += cr50Mapper.insertPfuArea(detailMap); // 삭제하고 전부 다시 등록처리함. (일련번호 또는 정렬순서)
                }
            }
        }


        deleteCnt += cr50Mapper.deletePfuSalesCdAll(paramMap); // 동록된 SalesCd 일괄 삭제 처리

        // SalesCd ListRow를 가져옵니다.
        List<Map<String, String>> salesCdListArr = gsonDtl.fromJson(paramMap.get("salesCdListRow"), dtlMap);

        // 정보 저장
        if (salesCdListArr != null && !salesCdListArr.isEmpty()) {
            for (Map<String, String> detailMap : salesCdListArr) {
                detailMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
                String createId = detailMap.get("creatId");
                if (createId == null || "".equals(createId)) { // 추가항목 추가항목은 신규 Insert 임.
                    detailMap.put("creatId", paramMap.get("userId"));
                    detailMap.put("creatDttm", sysCreateDttm);
                    detailMap.put("creatPgm", paramMap.get("pgmId"));
                    detailMap.put("udtId", "");
                    detailMap.put("udtPgm", "");
                    detailMap.put("udtDttm", "");
                } else {
                    detailMap.put("udtId", paramMap.get("userId"));
                    detailMap.put("udtDttm", sysCreateDttm);
                    detailMap.put("udtPgm", paramMap.get("pgmId"));
                }

                result += cr50Mapper.insertPfuSalesCd(detailMap);
            }
        }
        // ---------------------------------------------------------------
        // 첨부 화일 처리 시작
        // ---------------------------------------------------------------
        if (uploadFileList != null && uploadFileList.size() > 0) {
            paramMap.put("fileTrgtTyp", paramMap.get("pgmId"));
            paramMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
            cm08Svc.uploadFile(paramMap, mRequest);
        }

        if (deleteFileList != null) {
            for (String fileKey : deleteFileList) {
                cm08Svc.deleteFile(fileKey);
            }
        }
        // ---------------------------------------------------------------
        // 첨부 화일 처리 끝
        // ---------------------------------------------------------------

        // ---------------------------------------------------------------
        // 결재처리.
        // ---------------------------------------------------------------
        String ordrsNo = paramMap.get("ordrsNo");
        String salesCd = paramMap.get("salesCd");
        String fileTrgtKey = paramMap.get("fileTrgtKey");
        String coCd = paramMap.get("coCd");
        String pgmId = paramMap.get("pgmId");
        String userId = paramMap.get("userId");
        String verNo = paramMap.get("verNo");

        paramMap.put("reqNo", fileTrgtKey);
        List<Map<String, String>> sharngChk = QM01Mapper.deleteWbsSharngListChk(paramMap); 
        if (sharngChk != null && !sharngChk.isEmpty()) {
            // QM01Mapper.deleteWbsSharngList(paramMap); 
            QM01Mapper.deleteApprovalList(paramMap); 
        }


        // Process sharing data
        processInformation(paramMap.get("rowSharngListArr"), "T", QM01Mapper::insertWbsSharngList, fileTrgtKey, coCd, ordrsNo, salesCd, pgmId, userId, verNo);

        // Process approval data
        processInformation(paramMap.get("rowApprovalListArr"), "S", QM01Mapper::insertWbsApprovalList, fileTrgtKey, coCd, ordrsNo, salesCd, pgmId, userId, verNo);

        return result;
    }

    @Override
    public void validatePfuFileAuth(Map<String, String> paramMap, boolean isUpdate) throws Exception {
        Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
        Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();

        HashMap<String, String> param = new HashMap<>();
        param.put("userId", paramMap.get("userId"));
        param.put("coCd", paramMap.get("coCd"));
        param.put("comonCd", paramMap.get("comonCd"));

        List<Map<String, String>> uploadFileList = gsonDtl.fromJson(paramMap.get("uploadFileArr"), dtlMap);
        if (uploadFileList != null && !uploadFileList.isEmpty()) {
            param.put("jobType", "fileUp");
            cm15Svc.selectFileAuthCheck(param);
        }

        if (isUpdate) {
            String[] deleteFileArr = gsonDtl.fromJson(paramMap.get("deleteFileArr"), String[].class);
            List<String> deleteFileList = deleteFileArr != null ? Arrays.asList(deleteFileArr) : Collections.emptyList();
            for (String fileKey : deleteFileList) {
                Map<String, String> fileInfo = cm08Svc.selectFileInfo(fileKey);
                if (fileInfo != null) {
                    param.put("comonCd", fileInfo.get("comonCd"));
                    param.put("jobType", "fileDelete");
                    cm15Svc.selectFileAuthCheck(param);
                }
            }
        }
    }

    @Override
    public int insertPfuDataOnly(Map<String, String> paramMap) throws Exception {
        Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
        Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();

        int result = cr50Mapper.insertPfu(paramMap);

        String sysCreateDttm = cr50Mapper.selectSystemCreateDttm(paramMap);
        int newSeq = 0;
        for (int i = 1; i <= 6; i++) {
            String key = "a0" + i + "ListRow";
            List<Map<String, String>> aListArr = gsonDtl.fromJson(paramMap.get(key), dtlMap);
            if (aListArr != null && !aListArr.isEmpty()) {
                for (Map<String, String> detailMap : aListArr) {
                    detailMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
                    newSeq += 1;
                    detailMap.put("pfuSeq", Integer.toString(newSeq));
                    detailMap.put("sortNo", Integer.toString(newSeq));

                    String area = detailMap.get("partDiv");
                    detailMap.put("partId", area + String.format("%02d", newSeq));

                    detailMap.put("creatId", paramMap.get("userId"));
                    detailMap.put("creatDttm", sysCreateDttm);
                    detailMap.put("creatPgm", paramMap.get("pgmId"));
                    detailMap.put("udtId", "");
                    detailMap.put("udtDttm", "");
                    detailMap.put("udtPgm", "");

                    result += cr50Mapper.insertPfuArea(detailMap);
                }
            }
        }

        List<Map<String, String>> salesCdListArr = gsonDtl.fromJson(paramMap.get("salesCdListRow"), dtlMap);
        if (salesCdListArr != null && !salesCdListArr.isEmpty()) {
            for (Map<String, String> detailMap : salesCdListArr) {
                detailMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
                detailMap.put("creatId", paramMap.get("userId"));
                detailMap.put("creatDttm", sysCreateDttm);
                detailMap.put("creatPgm", paramMap.get("pgmId"));

                result += cr50Mapper.insertPfuSalesCd(detailMap);
            }
        }

        return result;
    }

    @Override
    public int updatePfuDataOnly(Map<String, String> paramMap) throws Exception {
        Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
        Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();

        int result = cr50Mapper.updatePfu(paramMap);

        cr50Mapper.deletePfuAreaAll(paramMap);
        String sysCreateDttm = cr50Mapper.selectSystemCreateDttm(paramMap);
        int newSeq = 0;
        for (int i = 1; i <= 6; i++) {
            String key = "a0" + i + "ListRow";
            List<Map<String, String>> aListArr = gsonDtl.fromJson(paramMap.get(key), dtlMap);
            if (aListArr != null && !aListArr.isEmpty()) {
                for (Map<String, String> detailMap : aListArr) {
                    detailMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
                    newSeq += 1;
                    detailMap.put("pfuSeq", Integer.toString(newSeq));
                    detailMap.put("sortNo", Integer.toString(newSeq));

                    String area = detailMap.get("partDiv");
                    detailMap.put("partId", area + String.format("%02d", newSeq));

                    String originData = detailMap.get("originData");
                    String checkData = detailMap.get("checkData");
                    if ("I".equals(detailMap.get("updChk"))) {
                        detailMap.put("creatId", paramMap.get("userId"));
                        detailMap.put("creatDttm", sysCreateDttm);
                        detailMap.put("creatPgm", paramMap.get("pgmId"));
                        detailMap.put("udtId", "");
                        detailMap.put("udtPgm", "");
                        detailMap.put("udtDttm", "");
                    } else if (originData != null && originData.equals(checkData)) {
                        // unchanged
                    } else {
                        detailMap.put("udtId", paramMap.get("userId"));
                        detailMap.put("udtPgm", paramMap.get("pgmId"));
                        detailMap.put("udtDttm", sysCreateDttm);
                    }

                    result += cr50Mapper.insertPfuArea(detailMap);
                }
            }
        }

        cr50Mapper.deletePfuSalesCdAll(paramMap);
        List<Map<String, String>> salesCdListArr = gsonDtl.fromJson(paramMap.get("salesCdListRow"), dtlMap);
        if (salesCdListArr != null && !salesCdListArr.isEmpty()) {
            for (Map<String, String> detailMap : salesCdListArr) {
                detailMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
                String createId = detailMap.get("creatId");
                if (createId == null || "".equals(createId)) {
                    detailMap.put("creatId", paramMap.get("userId"));
                    detailMap.put("creatDttm", sysCreateDttm);
                    detailMap.put("creatPgm", paramMap.get("pgmId"));
                    detailMap.put("udtId", "");
                    detailMap.put("udtPgm", "");
                    detailMap.put("udtDttm", "");
                } else {
                    detailMap.put("udtId", paramMap.get("userId"));
                    detailMap.put("udtDttm", sysCreateDttm);
                    detailMap.put("udtPgm", paramMap.get("pgmId"));
                }

                result += cr50Mapper.insertPfuSalesCd(detailMap);
            }
        }

        return result;
    }

    @Override
    public void finalizePfuPostSave(Map<String, String> paramMap, MultipartHttpServletRequest mRequest, boolean isUpdate) throws Exception {
        Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
        Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();

        List<Map<String, String>> uploadFileList = gsonDtl.fromJson(paramMap.get("uploadFileArr"), dtlMap);
        if (uploadFileList != null && !uploadFileList.isEmpty()) {
            paramMap.put("fileTrgtTyp", paramMap.get("pgmId"));
            paramMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
            cm08Svc.uploadFile(paramMap, mRequest);
        }

        if (isUpdate) {
            String[] deleteFileArr = gsonDtl.fromJson(paramMap.get("deleteFileArr"), String[].class);
            if (deleteFileArr != null) {
                for (String fileKey : deleteFileArr) {
                    cm08Svc.deleteFile(fileKey);
                }
            }
        }

        String ordrsNo = paramMap.get("ordrsNo");
        String salesCd = paramMap.get("salesCd");
        String fileTrgtKey = paramMap.get("fileTrgtKey");
        String coCd = paramMap.get("coCd");
        String pgmId = paramMap.get("pgmId");
        String userId = paramMap.get("userId");
        String verNo = isUpdate ? paramMap.get("verNo") : "1";

        paramMap.put("reqNo", fileTrgtKey);
        List<Map<String, String>> sharngChk = QM01Mapper.deleteWbsSharngListChk(paramMap);
        if (sharngChk != null && !sharngChk.isEmpty()) {
            QM01Mapper.deleteApprovalList(paramMap);
        }

        processInformation(paramMap.get("rowSharngListArr"), "T", QM01Mapper::insertWbsSharngList, fileTrgtKey, coCd, ordrsNo, salesCd, pgmId, userId, verNo);
        processInformation(paramMap.get("rowApprovalListArr"), "S", QM01Mapper::insertWbsApprovalList, fileTrgtKey, coCd, ordrsNo, salesCd, pgmId, userId, verNo);
    }

    @Override
    public void rollbackInsertedPfu(Map<String, String> paramMap) throws Exception {
        String fileTrgtKey = paramMap.get("fileTrgtKey");
        if (fileTrgtKey == null || fileTrgtKey.trim().isEmpty()) {
            return;
        }
        Map<String, String> keyMap = new HashMap<>();
        keyMap.put("fileTrgtKey", fileTrgtKey);
        keyMap.put("reqNo", fileTrgtKey);
        keyMap.put("coCd", paramMap.get("coCd"));

        cr50Mapper.deletePfuNo(keyMap);
        cr50Mapper.deletePfuAreaAll(keyMap);
        cr50Mapper.deletePfuSalesCdAll(keyMap);
        QM01Mapper.deleteApprovalList(keyMap);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> capturePfuSnapshot(Map<String, String> paramMap) {
        Map<String, Object> snapshot = new HashMap<>();
        String fileTrgtKey = paramMap.get("fileTrgtKey");
        snapshot.put("fileTrgtKey", fileTrgtKey);

        Map<String, String> queryMap = new HashMap<>();
        queryMap.put("fileTrgtKey", fileTrgtKey);
        queryMap.put("verNo", paramMap.get("verNo"));

        Map<String, Object> rawMaster = (Map<String, Object>) (Map<?, ?>) cr50Mapper.selectPfuInfo(queryMap);
        Map<String, String> masterFlat = new HashMap<>();
        if (rawMaster != null) {
            for (Map.Entry<String, Object> entry : rawMaster.entrySet()) {
                String k = entry.getKey();
                Object v = entry.getValue();
                if ("resultClob".equalsIgnoreCase(k) && v instanceof List) {
                    List<?> clobList = (List<?>) v;
                    if (!clobList.isEmpty() && clobList.get(0) instanceof Map) {
                        Map<?, ?> clobMap = (Map<?, ?>) clobList.get(0);
                        for (Map.Entry<?, ?> ce : clobMap.entrySet()) {
                            if (ce.getKey() != null) {
                                masterFlat.put(String.valueOf(ce.getKey()), ce.getValue() == null ? "" : String.valueOf(ce.getValue()));
                            }
                        }
                    }
                } else if (v != null && !(v instanceof List) && !(v instanceof Map)) {
                    masterFlat.put(k, String.valueOf(v));
                }
            }
        }
        snapshot.put("master", masterFlat);

        Map<String, String> areaQuery = new HashMap<>();
        areaQuery.put("fileTrgtKey", fileTrgtKey);
        areaQuery.put("verNo", paramMap.get("verNo"));
        List<Map<String, String>> areaList = cr50Mapper.selectPFUAreaRetriveList(areaQuery);
        snapshot.put("areaList", areaList != null ? areaList : Collections.emptyList());

        List<Map<String, String>> salesCdList = cr50Mapper.selectPfuSalesCdRawList(areaQuery);
        snapshot.put("salesCdList", salesCdList != null ? salesCdList : Collections.emptyList());

        return snapshot;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean hasPfuReportContentChanged(Map<String, Object> snapshot, Map<String, String> paramMap) {
        if (snapshot == null) {
            return true;
        }
        Map<String, String> oldMaster = (Map<String, String>) snapshot.get("master");
        if (oldMaster == null || oldMaster.isEmpty()) {
            return true;
        }

        // 1. Master scalar fields
        String[] scalarFields = {
            "salesCd", "ctrtNm", "prdtDiv", "pfuPrdtDiv", "prdtTyp", "prdtCav", "prdtStep",
            "mngId", "clntMngNm", "clntMngHp", "clntMngEmail",
            "transOpt", "transInfo", "transVehicle", "installAddr", "useYn",
            "fromCoCd", "fromClnt", "fromOrdrsNo", "fromSalesCd", "fromPfuNo",
            "fromPfuVerNo", "fromPfuPrdtDiv", "fromPrdtTyp", "fromPrdtCav", "fromPrdtCd", "fromPrdtStep"
        };
        for (String field : scalarFields) {
            String oldVal = normalizeStr(oldMaster.get(field));
            String newVal = normalizeStr(paramMap.get(field));
            if (!Objects.equals(oldVal, newVal)) {
                logger.info("PFU content changed [master.{}]: '{}' -> '{}'", field, oldVal, newVal);
                return true;
            }
        }

        // 2. Date fields (DB: YYYY-MM-DD vs Form: YYYYMMDD)
        String[] dateFields = { "ctrtDt", "prdctnDt", "acptncDt" };
        for (String field : dateFields) {
            String oldVal = normalizeDateStr(oldMaster.get(field));
            String newVal = normalizeDateStr(paramMap.get(field));
            if (!Objects.equals(oldVal, newVal)) {
                logger.info("PFU content changed [date.{}]: '{}' -> '{}'", field, oldVal, newVal);
                return true;
            }
        }

        // 3. Numeric/comma fields
        String[] numFields = { "gateWidth", "gateHeight" };
        for (String field : numFields) {
            String oldVal = normalizeNumStr(oldMaster.get(field));
            String newVal = normalizeNumStr(paramMap.get(field));
            if (!Objects.equals(oldVal, newVal)) {
                logger.info("PFU content changed [num.{}]: '{}' -> '{}'", field, oldVal, newVal);
                return true;
            }
        }

        // 4. CLOB fields (normalize line endings)
        String[] clobFields = { "ctrtRmk", "custReq", "spareList", "pfuEtc" };
        for (String field : clobFields) {
            String oldVal = normalizeClobStr(oldMaster.get(field));
            String newVal = normalizeClobStr(paramMap.get(field));
            if (!Objects.equals(oldVal, newVal)) {
                logger.info("PFU content changed [clob.{}]", field);
                return true;
            }
        }

        // 5. SalesCd list (TB_CR50D02)
        Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
        Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();

        List<Map<String, String>> oldSalesList = (List<Map<String, String>>) snapshot.get("salesCdList");
        List<Map<String, String>> newSalesList = gsonDtl.fromJson(paramMap.get("salesCdListRow"), dtlMap);
        List<String> oldSalesNorm = normalizeSalesCdList(oldSalesList);
        List<String> newSalesNorm = normalizeSalesCdList(newSalesList);
        if (!Objects.equals(oldSalesNorm, newSalesNorm)) {
            logger.info("PFU content changed [salesCdList]: {} -> {}", oldSalesNorm.size(), newSalesNorm.size());
            return true;
        }

        // 6. Area list (TB_CR50D01) - compare only when a01..a06 params are submitted
        boolean hasAreaParam = false;
        List<Map<String, String>> incomingAreas = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            String key = "a0" + i + "ListRow";
            if (paramMap.containsKey(key) && paramMap.get(key) != null) {
                hasAreaParam = true;
                List<Map<String, String>> partList = gsonDtl.fromJson(paramMap.get(key), dtlMap);
                if (partList != null) {
                    incomingAreas.addAll(partList);
                }
            }
        }
        if (hasAreaParam) {
            List<Map<String, String>> oldAreaList = (List<Map<String, String>>) snapshot.get("areaList");
            List<String> oldAreaNorm = normalizeAreaList(oldAreaList);
            List<String> newAreaNorm = normalizeAreaList(incomingAreas);
            if (!Objects.equals(oldAreaNorm, newAreaNorm)) {
                logger.info("PFU content changed [areaList]: {} -> {}", oldAreaNorm.size(), newAreaNorm.size());
                return true;
            }
        }

        return false;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void restorePfuSnapshot(Map<String, Object> snapshot) throws Exception {
        if (snapshot == null) {
            return;
        }
        String fileTrgtKey = (String) snapshot.get("fileTrgtKey");
        if (fileTrgtKey == null || fileTrgtKey.trim().isEmpty()) {
            return;
        }

        Map<String, String> oldMaster = (Map<String, String>) snapshot.get("master");
        if (oldMaster != null && !oldMaster.isEmpty()) {
            Map<String, String> restoreMaster = new HashMap<>(oldMaster);
            restoreMaster.put("fileTrgtKey", fileTrgtKey);
            cr50Mapper.restorePfuMaster(restoreMaster);
        }

        Map<String, String> keyMap = new HashMap<>();
        keyMap.put("fileTrgtKey", fileTrgtKey);

        cr50Mapper.deletePfuAreaAll(keyMap);
        List<Map<String, String>> oldAreaList = (List<Map<String, String>>) snapshot.get("areaList");
        if (oldAreaList != null) {
            for (Map<String, String> row : oldAreaList) {
                Map<String, String> safeRow = toSafeStringMap(row);
                safeRow.put("fileTrgtKey", fileTrgtKey);
                cr50Mapper.insertPfuArea(safeRow);
            }
        }

        cr50Mapper.deletePfuSalesCdAll(keyMap);
        List<Map<String, String>> oldSalesList = (List<Map<String, String>>) snapshot.get("salesCdList");
        if (oldSalesList != null) {
            for (Map<String, String> row : oldSalesList) {
                Map<String, String> safeRow = toSafeStringMap(row);
                safeRow.put("fileTrgtKey", fileTrgtKey);
                cr50Mapper.insertPfuSalesCd(safeRow);
            }
        }
    }

    private String normalizeStr(Object val) {
        if (val == null) return "";
        return String.valueOf(val).trim();
    }

    private String normalizeDateStr(Object val) {
        return normalizeStr(val).replace("-", "");
    }

    private String normalizeNumStr(Object val) {
        return normalizeStr(val).replace(",", "");
    }

    private String normalizeClobStr(Object val) {
        if (val == null) return "";
        return String.valueOf(val).replace("\r\n", "\n").replace("\r", "\n").trim();
    }

    private List<String> normalizeSalesCdList(List<Map<String, String>> list) {
        List<String> out = new ArrayList<>();
        if (list == null) return out;
        for (Map<String, String> row : list) {
            if (row == null) continue;
            String joined = String.join("|",
                normalizeStr(row.get("ordrsCoCd")),
                normalizeStr(row.get("ordrsNo")),
                normalizeStr(row.get("salesCd")),
                normalizeStr(row.get("ordrsDtlDiv10")),
                normalizeStr(row.get("ordrsDtlDiv20")),
                normalizeStr(row.get("ordrsDtlDiv30")),
                normalizeStr(row.get("prdtCd")),
                normalizeStr(row.get("itemDiv")),
                normalizeNumStr(row.get("ordrsQty")),
                normalizeStr(row.get("mctype")),
                normalizeStr(row.get("eqpNm")),
                normalizeStr(row.get("dtlRmk"))
            );
            out.add(joined);
        }
        Collections.sort(out);
        return out;
    }

    private List<String> normalizeAreaList(List<Map<String, String>> list) {
        List<String> out = new ArrayList<>();
        if (list == null) return out;
        for (Map<String, String> row : list) {
            if (row == null) continue;
            String joined = String.join("|",
                normalizeStr(row.get("pfuPrdtDiv")),
                normalizeStr(row.get("areaDiv")),
                normalizeStr(row.get("partDiv")),
                normalizeStr(row.get("partNm")),
                normalizeStr(row.get("partStd")),
                normalizeStr(row.get("partCust")),
                normalizeStr(row.get("partConf")),
                normalizeStr(row.get("partEtc")),
                normalizeStr(row.get("stdChk")),
                normalizeStr(row.get("indChk")),
                normalizeStr(row.get("orgPartId"))
            );
            out.add(joined);
        }
        return out;
    }

    private Map<String, String> toSafeStringMap(Map<String, String> src) {
        Map<String, String> safe = new HashMap<>();
        if (src == null) return safe;
        for (Map.Entry<?, ?> e : ((Map<?, ?>) src).entrySet()) {
            if (e.getKey() != null) {
                safe.put(String.valueOf(e.getKey()), e.getValue() == null ? "" : String.valueOf(e.getValue()));
            }
        }
        return safe;
    }

    @Override
    public int deletePfuNo(Map<String, String> paramMap) throws Exception {
        // ---------------------------------------------------------------
        // 첨부 화일 권한체크 시작 -->삭제 권한 없으면 Exception, 관련 화일 전체 체크
        // 필수값 : jobType, userId, comonCd
        // ---------------------------------------------------------------
        List<Map<String, String>> deleteFileList = cm08Svc.selectFileListAll(paramMap);
        HashMap<String, String> param = new HashMap<>();
        param.put("jobType", "fileDelete");
        param.put("coCd", paramMap.get("coCd"));
        param.put("userId", paramMap.get("userId"));
        if (deleteFileList.size() > 0) {
            for (Map<String, String> dtl : deleteFileList) {
                // 접근 권한 없으면 Exception 발생
                param.put("comonCd", dtl.get("comonCd"));

                cm15Svc.selectFileAuthCheck(param);
            }
        }
        // ---------------------------------------------------------------
        // 첨부 화일 권한체크 끝
        // ---------------------------------------------------------------

        // 1명이라도 결재완료이면 'Y' 아니면 'N'
        String deleteCheck = cr50Mapper.selectPfuDeleteCheck(paramMap);
        if ("Y".equals(deleteCheck)) {
            // 한명이라도 결재가 완료되면 삭제는 불가능합니다.
            throw new Exception("결재완료건이 있습니다. 확인바랍니다.");
        }

        int result = cr50Mapper.deletePfuNo(paramMap);
//          //상세내역 삭제
        result += cr50Mapper.deletePfuAreaAll(paramMap);
        // SalesCd 삭제
        result += cr50Mapper.deletePfuSalesCdAll(paramMap);

        // 결재요청정보 삭제처리
        result += QM01Mapper.deleteApprovalList(paramMap);

        // ---------------------------------------------------------------
        // 첨부 화일 처리 시작 (처음 등록시에는 화일 삭제할게 없음)
        // ---------------------------------------------------------------
        if (deleteFileList.size() > 0) {
            for (Map<String, String> deleteDtl : deleteFileList) {
                String fileKey = deleteDtl.get("fileKey").toString();
                cm08Svc.deleteFile(fileKey);
            }
        }
        // ---------------------------------------------------------------
        // 첨부 화일 처리 끝
        // ---------------------------------------------------------------
        return result;
    }


    // PFU복사부분 시작
    @Override
    public int copy_cr50(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
        Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
        Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
        }.getType();
        HashMap<String, String> param = new HashMap<>();
        param.put("userId", paramMap.get("userId"));

        // 데이터처리 시작
        int result = 0;
        int resultDel = 0;

        // 상세수정
        List<Map<String, String>> dtlParam = gsonDtl.fromJson(paramMap.get("detailArr"), dtlMap);
        for (Map<String, String> dtl : dtlParam) {
            String dataChk = dtl.get("dataChk").toString();
            // "dataChk" 값을 확인하여 "I"인 경우 세부정보를 삽입
            if ("I".equals(dataChk)) {
                // 데이터 처리
//                  resultDel = cr50Mapper.delete_cr50_master(dtl);
//                  resultDel = cr50Mapper.delete_cr50_detail(dtl);
                result += cr50Mapper.copy_cr50_master(dtl); // TB_CR50M01 마스터 정보 복사
                result += cr50Mapper.copy_cr50_detail(dtl); // TB_CR50D01 상세내역 복사
                result += cr50Mapper.copy_cr50_salescd(dtl); // TB_CR50D02 salesCd내역 복사
            }
        }
        // 데이터 처리 끝
        return result;
    }

    @Override
    public int selectPfuCopyTargetListCount(Map<String, String> paramMap) {
        return cr50Mapper.selectPfuCopyTargetListCount(paramMap);
    }

    @Override
    public List<Map<String, String>> selectPfuCopyTargetList(Map<String, String> paramMap) {
        return cr50Mapper.selectPfuCopyTargetList(paramMap);
    }

    @Override
    public int selectPfuIsThereListCount(Map<String, String> paramMap) {
        return cr50Mapper.selectPfuIsThereListCount(paramMap);
    }


    @Override
    public List<Map<String, String>> selectTagetSalesCodeList(Map<String, String> paramMap) {
        return cr50Mapper.selectTagetSalesCodeList(paramMap);
    }

    @Override
    public List<Map<String, String>> selectPfuReferenceTargetList(Map<String, String> paramMap) {
        return cr50Mapper.selectPfuReferenceTargetList(paramMap);
    }

    // 그리드 카운트
    @Override
    public int selectPfuReferenceTargetListCount(Map<String, String> paramMap) {
        return cr50Mapper.selectPfuReferenceTargetListCount(paramMap);
    }

    @Override
    public List<Map<String, String>> selectIssueReferenceList(Map<String, String> paramMap) {
        return cr50Mapper.selectIssueReferenceList(paramMap);
    }

    @Override
    public List<Map<String, String>> selectImprovementReferenceList(Map<String, String> paramMap) {
        return cr50Mapper.selectImprovementReferenceList(paramMap);
    }

    @Override
    public int updatePfuVersionUpProcess(Map<String, String> paramMap) throws Exception {

        // 버전업시 첨부 파일 처리에 대한 copy 기능 구현 필요
        //
        // ---------------------------------------------------------------
        // 첨부 화일 권한체크 시작 -->삭제 권한 없으면 Exception, 관련 화일 전체 체크
        // 필수값 : jobType, userId, comonCd
        // ---------------------------------------------------------------
//        List<Map<String, String>> deleteFileList = cm08Svc.selectFileListAll(paramMap);
//        HashMap<String, String> param = new HashMap<>();
//        param.put("jobType", "fileDelete");
//        param.put("userId", paramMap.get("userId"));
//        if (deleteFileList.size() > 0) {
//            for (Map<String, String> dtl : deleteFileList) {
//                // 접근 권한 없으면 Exception 발생
//                param.put("comonCd", dtl.get("comonCd"));
//
//                cm15Svc.selectFileAuthCheck(param);
//            }
//        }
        // ---------------------------------------------------------------
        // 첨부 화일 권한체크 끝
        // ---------------------------------------------------------------

        // 1명이라도 결재완료이면 'Y' 아니면 'N'
//        String deleteCheck = cr50Mapper.selectPfuDeleteCheck(paramMap);
//        if ("Y".equals(deleteCheck)) {
//            // 한명이라도 결재가 완료되면 삭제는 불가능합니다.
//            throw new Exception("결재완료건이 있습니다. 확인바랍니다.");
//        }

        // 버젼업 작업 진행 내역
        // 1. TB_CR50M01의 자료를 TB_CR50M01_HIST에 복사
        // 2. TB_CR50D01의 자료를 TB_CR50D01_HIST에 복사 TB_CR50M01의 VER_NO 적용
        // 3. TB_CR50D02의 자료를 TB_CR50D02_HIST에 복사 TB_CR50M01의 VER_NO 적용
        // 4. TB_CR50M01의 VER_NO + 1 로 변경함.
        // 5. 결재정보는 버젼별로 관리됨으로 조회 안됨.

        // Master 이력
        int result = cr50Mapper.insertPfuMasterHistory(paramMap);
        // 상세내역 이력
        result += cr50Mapper.insertPfuDetailHistory(paramMap);
        // SalesCd 이력
        result += cr50Mapper.insertPfuSalesCdHistory(paramMap);

        // MasterVerNo + 1
        result += cr50Mapper.updatePfuMasterVersionUp(paramMap);
        // 결재요청정보 삭제처리
//        result += cr50Mapper.insertPfuTodoMaster(paramMap);

        // ---------------------------------------------------------------
        // 첨부 화일 처리 시작 (처음 등록시에는 화일 삭제할게 없음)
        // ---------------------------------------------------------------
//        if (deleteFileList.size() > 0) {
//            for (Map<String, String> deleteDtl : deleteFileList) {
//                String fileKey = deleteDtl.get("fileKey").toString();
//                cm08Svc.deleteFile(fileKey);
//            }
//        }
//        // ---------------------------------------------------------------
        // 첨부 화일 처리 끝
        // ---------------------------------------------------------------
        return result;
    }

}
