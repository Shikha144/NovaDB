package novadb.log;

import novadb.storage.Record;
import novadb.storage.RecordId;

/**
 * Purge çº¿ç¨‹ï¼Œè´Ÿè´£æ¸…ç†é€»è¾‘åˆ é™¤çš„è¡Œè®°å½•å’Œ undo log
 * <P>æ­¤ç±»çš„å®žçŽ°ä¸æ˜¯å¿…è¦çš„ï¼Œæ—¨åœ¨å­¦ä¹  MVCC ä¸Žé€»è¾‘åˆ é™¤ä¹‹é—´çš„å…³ç³»</P>
 * @Author happysnaker
 * @Date 2022/11/29
 * @Email happysnaker@foxmail.com
 */
public class Purge {

    public static void addLogicalDeleteRecord(RecordId record) {

    }


    public static void addLogicalDeleteUndoLog(UndoLogId log) {

    }
}

