package novadb.replication;

import novadb.common.ByteArray;
import novadb.common.ByteList;
import novadb.common.DbSerializable;
import novadb.exception.ParseException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Raft æ—¥å¿—ï¼ŒåŒ…å«ä¸€æ•´ä¸ªå·²æäº¤äº‹åŠ¡è¯­å¥ï¼ˆé™¤åŽ» begin å’Œ commitï¼‰
 *
 * @Author happysnaker
 * @Date 2022/12/10
 * @Email happysnaker@foxmail.com
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LogEntry implements DbSerializable, Cloneable {
    /**
     * äº‹åŠ¡æŒ‰é¡ºåºäº§ç”Ÿçš„ sql è¯­å¥
     */
    private List<String> sqlList;

    /**
     * äº‹åŠ¡ IDï¼Œ-1 ä»£è¡¨æ²¡æœ‰äº‹åŠ¡å¼€å¯
     */
    private long xid = -1;

    /**
     * æ—¥å¿—åœ¨æ–‡ä»¶ä¸­çš„åç§»
     */
    transient private long fileOffset = -1;

    /**
     * æ—¥å¿—äº§ç”Ÿæ—¶é¢†å¯¼äººçš„ä»»æœŸ
     */
    private long term;

    /**
     * æ—¥å¿—ç´¢å¼•ä¸‹æ ‡
     */
    transient private long index;

    @Override
    public ByteArray serialized() {
        ByteArray byteAr = new ByteList();
        byteAr.writeLong(xid);
        for (String s : sqlList) {
            byteAr.writeInt(s.getBytes(StandardCharsets.UTF_8).length);
            byteAr.writeString(s);
        }
        int length = byteAr.length();
        return byteAr.writeInt(length);
    }

    /**
     * ä»Žç£ç›˜åºåˆ—ä¸­è¯»å–å­—èŠ‚æ•°ç»„åˆå§‹åŒ–
     */
    public static LogEntry parse(ByteArray data) throws ParseException {
        int length = data.readInt(data.length() - 4);
        data = data.subArray(0, data.length() - 4);
        if (length != data.length()) {
            throw new ParseException("Data length not equals.");
        }

        data.rewindReadPos();

        LogEntry entry = new LogEntry();
        entry.xid = data.readLong();
        entry.sqlList = new ArrayList<>();
        while (data.hasNextInt()) {
            length = data.readInt();
            entry.sqlList.add(data.readString(length));
        }
        if (data.nextBytes() != 0) {
            throw new ParseException("Data length not equals.");
        }
        return entry;
    }

    @Override
    public LogEntry clone() {
        try {
            LogEntry clone = (LogEntry) super.clone();
            // TODO: copy mutable state here, so the clone can't change the internals of the original
            clone.setSqlList(new ArrayList<>(sqlList));
            clone.setXid(xid);
            clone.setTerm(term);
            clone.setFileOffset(fileOffset);
            clone.setIndex(index);
            return clone;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError();
        }
    }
}

