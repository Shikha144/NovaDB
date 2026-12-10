package novadb.common;


import novadb.storage.StringField;
import lombok.val;

import java.io.Serializable;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * <p>åœ¨ NOVADB ä¸­ï¼Œä»»ä½•å­˜å‚¨éƒ½æ˜¯åŸºäºŽ byte å­—èŠ‚æ•°ç»„çš„ï¼Œä¸ºæ­¤æˆ‘ä»¬æä¾›äº†ä¸€ç»„æ–¹ä¾¿æ“ä½œå­—èŠ‚æ•°ç»„çš„ç±»ï¼Œæ­¤ç±»å…·å¤‡å¦‚ä¸‹åŠŸèƒ½ï¼š</P>
 * <ul>
 *     <li>æ­¤ç±»æä¾›äº†ä¸°å¯Œçš„æž„é€ å‡½æ•°ï¼Œå¯ä»¥ä¾¿æ·çš„å°†å¤§éƒ¨åˆ†å¯¹è±¡è½¬æ¢ä¸º {@link ByteArray} å¯¹è±¡</li>
 *     <li>å°±åƒ {@link ByteBuffer#slice()} æ–¹æ³•ä¸€æ ·ï¼Œæ­¤ç±»çš„æŸäº›æž„é€ å‡½æ•°ä»¥åŠ {@link #subArray(int, int)} æ–¹æ³•åŒæ ·æ”¯æŒå…±äº«å­æ•°ç»„</li>
 *     <li>æ­¤ç±»ç»“åˆäº† {@link java.io.DataInputStream} å’Œ {@link java.io.DataOutputStream} çš„ä¼˜ç‚¹ï¼Œèƒ½å¤ŸåŸºäºŽè¯»å–ç‚¹å’Œå†™å…¥ç‚¹é¡ºåºå¤„ç†æ•°æ®</li>
 *     <li>æ­¤ç±»åŒæ ·æ”¯æŒä»ŽæŒ‡å®šåç§»è¯»å–æˆ–å†™å…¥æ•°æ®</li>
 * </ul>
 * å½“ç´¢å¼•è¶Šç•Œæ—¶ï¼Œæ­¤ç±»ä¼šæŠ›å‡º {@link IndexOutOfBoundsException} æˆ– {@link NoSuchElementException}<br>
 * <strong>æ­¤ç±»æ‰€æœ‰æ–¹æ³•ä¸æä¾›çº¿ç¨‹å®‰å…¨ä¿è¯</strong>
 * @Author Happysnaker
 * @Date 2022/11/15
 * @Email happysnaker@foxmail.com
 */
public class ByteArray implements Serializable, Cloneable {
    /**
     * æºæ•°ç»„
     */
    protected byte[] byteArray;
    /**
     * èµ·å§‹ç‚¹
     */
    protected int startPoint;
    /**
     * è¯»å–ç‚¹
     */
    protected int readPos;
    /**
     * å†™å…¥ç‚¹
     */
    protected int writePos;
    /**
     * å®žé™…å¯ç”¨çš„é•¿åº¦
     */
    protected int length;


    /**
     * èŽ·å–é•¿åº¦
     *
     * @return è¿”å›žå­—èŠ‚æ•°ç»„çš„å®žé™…é•¿åº¦
     */
    public int length() {
        return length;
    }


    /**
     * åˆ†é…ä¸€ä¸ªå¤§å°ä¸º capacity çš„å­—èŠ‚æ•°ç»„
     *
     * @param capacity åˆå§‹åŒ–å¤§å°
     * @return è¿”å›žä¸€ä¸ªå›ºå®šå®¹é‡çš„ ByteArray
     */
    public static ByteArray allocate(int capacity) {
        return new ByteArray(new byte[capacity]);
    }



    /**
     * æˆªå– [start, end) èŒƒå›´æž„é€ å­—å…±äº«èŠ‚æ•°ç»„ï¼Œå¦‚æžœ start == endï¼Œè¿™å°†æž„å»ºä¸€ä¸ªç©ºçš„å­—èŠ‚æ•°ç»„
     *
     * @param array æ•°ç»„
     * @param start èµ·å§‹ä½ç½®åŒ…å«åœ¨å†…
     * @param end   ç»ˆæ­¢ä½ç½®ä¸åŒ…å«åœ¨å†…
     */
    public ByteArray(byte[] array, int start, int end) {
        this.byteArray = array;
        this.startPoint = start;
        this.readPos = start;
        this.writePos = start;
        this.length = end - start;
    }

    /**
     * æˆªå– [start, array.length) èŒƒå›´æž„é€ å­—å…±äº«èŠ‚æ•°ç»„
     *
     * @param array æ•°ç»„
     * @param start èµ·å§‹ä½ç½®åŒ…å«åœ¨å†…
     */
    public ByteArray(byte[] array, int start) {
        this(array, start, array.length);
    }


    /**
     * ä»¥æ•´ä¸ªæºæ•°ç»„æž„é€ å­—å…±äº«èŠ‚æ•°ç»„
     *
     * @param array æ•°ç»„
     */
    public ByteArray(byte[] array) {
        this(array, 0);
    }


    /**
     * æž„é€ ä¸€ä¸ªä»…åŒ…å«å•ä¸ªå­—èŠ‚çš„å­—èŠ‚æ•°ç»„
     *
     * @param val
     */
    public ByteArray(byte val) {
        this(new byte[]{val}, 0);
    }


    /**
     * æž„é€ ä¸€ä¸ªä»…åŒ…å«å•ä¸ª short çš„å­—èŠ‚æ•°ç»„
     *
     * @param val
     */
    public ByteArray(short val) {
        this(ByteBuffer.allocate(Short.BYTES).putShort(val).array(), 0);
    }


    /**
     * æž„é€ ä¸€ä¸ªä»…åŒ…å«å•ä¸ª int çš„å­—èŠ‚æ•°ç»„
     *
     * @param val
     */
    public ByteArray(int val) {
        this(ByteBuffer.allocate(Integer.BYTES).putInt(val).array(), 0);
    }


    /**
     * æž„é€ ä¸€ä¸ªä»…åŒ…å«å•ä¸ª long çš„å­—èŠ‚æ•°ç»„
     *
     * @param val
     */
    public ByteArray(long val) {
        this(ByteBuffer.allocate(Long.BYTES).putLong(val).array(), 0);
    }

    /**
     * æž„é€ ä¸€ä¸ªä»…åŒ…å«å•ä¸ª double çš„å­—èŠ‚æ•°ç»„
     *
     * @param val
     */
    public ByteArray(double val) {
        this(ByteBuffer.allocate(Double.BYTES).putDouble(val).array(), 0);
    }

    /**
     * ä»¥ç¼“å†²æ•°ç»„æž„é€ å…±äº«å­—èŠ‚æ•°ç»„
     */
    public ByteArray(ByteBuffer buffer) {
        this(buffer.array(), 0);
    }


    /**
     * ä»¥å¤šä¸ªå­—èŠ‚æ•°ç»„æ‹¼æŽ¥æž„é€ å…±äº«å­—èŠ‚æ•°ç»„ï¼Œ<strong>æ³¨æ„ï¼Œè¿™å¹¶ä¸ä¼šè¿›è¡Œé€»è¾‘ä¸Šçš„ç»„åˆï¼Œè€Œæ˜¯ä¼šè¿›è¡Œæ·±æ‹·è´</strong>
     */
    public ByteArray(ByteArray... arrays) {
        int size = 0, idx = 0;
        for (ByteArray array : arrays) {
            size += array.length();
        }
        this.length = size;
        this.byteArray = new byte[size];
        this.startPoint = 0;
        for (ByteArray array : arrays) {
            for (int i = 0; i < array.length(); i++) {
                this.byteArray[idx++] = array.get(i);
            }
        }
    }


    /**
     * ä»¥å­—ç¬¦ä¸²æž„é€ å­—èŠ‚æ•°ç»„ï¼Œæ­¤æž„é€ å‡½æ•°å°†è°ƒç”¨ {@link String#getBytes(String)} å¹¶æŒ‡å®š {@link StandardCharsets#UTF_8} ç¼–ç æ–¹å¼èŽ·å–å­—èŠ‚æ•°ç»„
     *
     * @param str
     */
    public ByteArray(String str) {
        this(str.getBytes(StandardCharsets.UTF_8));
    }


    /**
     * æŒ‰ç…§ç»™å®šæ•´åž‹æ•°ç»„é¡ºåºå†™å…¥å¹¶æž„é€ å­—èŠ‚æ•°ç»„
     */
    public ByteArray(int... val) {
        int n = val.length;
        ByteBuffer buffer = ByteBuffer.allocate(Integer.BYTES * n);
        for (int x : val) {
            buffer.putInt(x);
        }
        byteArray = buffer.array();
        startPoint = 0;
        length = byteArray.length;
    }

    /**
     * ä»¥å­—èŠ‚é“¾è¡¨æž„é€ å…±äº«å­—èŠ‚æ•°ç»„
     */
    public ByteArray(List<Byte> bytes) {
        int n = bytes.size();
        this.byteArray = new byte[n];
        this.length = n;
        this.startPoint = 0;
        for (int i = 0; i < n; i++) {
            byteArray[i] = bytes.get(i);
        }
    }

    /**
     * åœ¨å…±äº«æ•°ç»„ä¸‹æ ‡ index å¤„è®¾ç½®å€¼
     *
     * @param index ä»Žé›¶å¼€å§‹çš„ä¸‹æ ‡
     * @param val   å¾…è®¾ç½®çš„å€¼
     * @throws IndexOutOfBoundsException å¦‚æžœä¸‹æ ‡å¤§äºŽæˆ–ç­‰äºŽå­—èŠ‚æ•°ç»„çš„é•¿åº¦æˆ–å°äºŽé›¶
     */
    public void set(int index, byte val) throws IndexOutOfBoundsException {
        if (index < 0 || index >= length())
            throw new IndexOutOfBoundsException(String.format("index %d out og bound [0, %d)", index, length()));
        byteArray[startPoint + index] = val;
    }

    /**
     * èŽ·å–å…±äº«æ•°ç»„ä¸‹æ ‡ index çš„å€¼
     *
     * @param index ä¸‹æ ‡
     * @throws IndexOutOfBoundsException å¦‚æžœä¸‹æ ‡å¤§äºŽæˆ–ç­‰äºŽå­—èŠ‚æ•°ç»„çš„é•¿åº¦æˆ–å°äºŽé›¶
     */
    public byte get(int index) throws IndexOutOfBoundsException {
        if (index < 0 || index >= length())
            throw new IndexOutOfBoundsException(String.format("index %d out og bound [0, %d)", index, length()));
        return byteArray[startPoint + index];
    }



    /**
     * å°†æ­¤å­—èŠ‚æ•°ç»„ä»Ž start ä½ç½®å‘åŽ array.length ä¸ªå­—èŠ‚æ›´æ–°ä¸ºå‚æ•° arrayï¼Œ<strong>update æ–¹æ³•ä¸ä¼šå¯¼è‡´å†™å…¥ç‚¹çš„å˜åŒ–</strong>
     *
     * @param start æ›´æ–°èµ·å§‹ä½ç½®åŒ…å«åœ¨å†…
     * @param array æ›´æ–°çš„æ•°æ®
     * @throws IndexOutOfBoundsException å¦‚æžœä¸‹æ ‡å¤§äºŽæˆ–ç­‰äºŽå­—èŠ‚æ•°ç»„çš„é•¿åº¦æˆ–å°äºŽé›¶
     */
    public void update(int start, ByteArray array) throws IndexOutOfBoundsException {
        for (int i = 0; i < array.length(); i++) {
            this.set(start + i, array.get(i));
        }
    }


    /**
     * å°†æ­¤æ•°ç»„ä»Ž start ä½ç½®å‘åŽ array.length ä¸ªå­—èŠ‚æ›´æ–°ä¸ºå‚æ•° arrayï¼Œ<strong>update æ–¹æ³•ä¸ä¼šå¯¼è‡´å†™å…¥ç‚¹çš„å˜åŒ–</strong>
     *
     * @param start æ›´æ–°èµ·å§‹ä½ç½®åŒ…å«åœ¨å†…
     * @param array æ›´æ–°çš„æ•°æ®
     * @throws IndexOutOfBoundsException å¦‚æžœä¸‹æ ‡å¤§äºŽæˆ–ç­‰äºŽå­—èŠ‚æ•°ç»„çš„é•¿åº¦æˆ–å°äºŽé›¶
     */
    public void update(int start, ByteBuffer array) {
        update(start, new ByteArray(array));
    }


    /**
     * å°†æ­¤æ•°ç»„ä»Ž start ä½ç½®å‘åŽ array.length ä¸ªå­—èŠ‚æ›´æ–°ä¸ºå‚æ•° arrayï¼Œ<strong>update æ–¹æ³•ä¸ä¼šå¯¼è‡´å†™å…¥ç‚¹çš„å˜åŒ–</strong>
     *
     * @param start æ›´æ–°èµ·å§‹ä½ç½®åŒ…å«åœ¨å†…
     * @param val   æ›´æ–°çš„æ•°æ®
     * @throws IndexOutOfBoundsException å¦‚æžœä¸‹æ ‡å¤§äºŽæˆ–ç­‰äºŽå­—èŠ‚æ•°ç»„çš„é•¿åº¦æˆ–å°äºŽé›¶
     */
    public void update(int start, short val) {
        update(start, new ByteArray(val));
    }

    /**
     * å°†æ­¤æ•°ç»„ä»Ž start ä½ç½®å‘åŽ array.length ä¸ªå­—èŠ‚æ›´æ–°ä¸ºå‚æ•° arrayï¼Œ<strong>update æ–¹æ³•ä¸ä¼šå¯¼è‡´å†™å…¥ç‚¹çš„å˜åŒ–</strong>
     *
     * @param start æ›´æ–°èµ·å§‹ä½ç½®åŒ…å«åœ¨å†…
     * @param val   æ›´æ–°çš„æ•°æ®
     * @throws IndexOutOfBoundsException å¦‚æžœä¸‹æ ‡å¤§äºŽæˆ–ç­‰äºŽå­—èŠ‚æ•°ç»„çš„é•¿åº¦æˆ–å°äºŽé›¶
     */
    public void update(int start, int val) {
        update(start, new ByteArray(val));
    }

    /**
     * å°†æ­¤æ•°ç»„ä»Ž start ä½ç½®å‘åŽ array.length ä¸ªå­—èŠ‚æ›´æ–°ä¸ºå‚æ•° arrayï¼Œ<strong>update æ–¹æ³•ä¸ä¼šå¯¼è‡´å†™å…¥ç‚¹çš„å˜åŒ–</strong>
     *
     * @param start æ›´æ–°èµ·å§‹ä½ç½®åŒ…å«åœ¨å†…
     * @param val   æ›´æ–°çš„æ•°æ®
     * @throws IndexOutOfBoundsException å¦‚æžœä¸‹æ ‡å¤§äºŽæˆ–ç­‰äºŽå­—èŠ‚æ•°ç»„çš„é•¿åº¦æˆ–å°äºŽé›¶
     */
    public void update(int start, long val) {
        update(start, new ByteArray(val));
    }

    /**
     * å°†æ­¤æ•°ç»„ä»Ž start ä½ç½®å‘åŽ array.length ä¸ªå­—èŠ‚æ›´æ–°ä¸ºå‚æ•° arrayï¼Œ<strong>update æ–¹æ³•ä¸ä¼šå¯¼è‡´å†™å…¥ç‚¹çš„å˜åŒ–</strong>
     *
     * @param start æ›´æ–°èµ·å§‹ä½ç½®åŒ…å«åœ¨å†…
     * @param string   æ›´æ–°çš„æ•°æ®
     * @throws IndexOutOfBoundsException å¦‚æžœä¸‹æ ‡å¤§äºŽæˆ–ç­‰äºŽå­—èŠ‚æ•°ç»„çš„é•¿åº¦æˆ–å°äºŽé›¶
     */
    public void update(int start, String string) {
        update(start, new ByteArray(string));
    }

    /**
     * æ­¤æ–¹æ³•ä»¥å¼•ç”¨çš„æ–¹å¼ä¼šè¿”å›žæºæ•°ç»„ï¼Œ<strong>æ­¤æ–¹æ³•ä¼šè¿”å›žå­˜å‚¨åœ¨æ­¤ ByteArray ä¸­çš„æºæ•°ç»„</strong><br>
     *
     * <p>ä¾‹å¦‚ï¼Œå¦‚æžœé€šè¿‡ {@link #ByteArray(byte[], int, int)} æ–¹æ³•åˆå§‹åŒ–çš„å¯¹è±¡ï¼Œæ­¤æ–¹æ³•ä¼šè¿”å›žå‚æ•°ä¸­çš„ byte æºæ•°ç»„ï¼Œè€Œä¸æ˜¯è¢«æˆªå–åŽçš„æ•°ç»„</p>
     *
     * @return è¿”å›žæºæ•°ç»„
     * @see #getByteArray()
     */
    public byte[] getRawByteArray() {
        return byteArray;
    }


    /**
     * æ­¤æ–¹æ³•ä»¥æ·±æ‹·è´çš„æ–¹å¼ä¼šè¿”å›žè¢«æˆªæ–­çš„æºæ•°ç»„
     * <p>ä¾‹å¦‚ï¼Œå¦‚æžœé€šè¿‡ {@link #ByteArray(byte[], int, int)} æ–¹æ³•åˆå§‹åŒ–çš„å¯¹è±¡ï¼Œæ­¤æ–¹æ³•ä¼šè¿”å›žå‚æ•°ä¸­çš„ byte æºæ•°ç»„ [startPos, endPos) æˆªå–çš„æ•°ç»„</p>
     *
     * @return ç”±äºŽéœ€è¦æˆªæ–­ï¼Œè¿”å›žä»¥æ·±æ‹·è´å½¢å¼è¿›è¡Œ
     * @see #subArray(int, int)
     */
    public byte[] getByteArray() {

        byte[] ans = new byte[length()];
        System.arraycopy(byteArray, startPoint, ans, 0, length());
        return ans;
    }


    /**
     * è®¾ç½®å½“å‰è¯»å–ç‚¹ä¸ºå¯¹åº”ä¸‹æ ‡
     *
     * @return è¿”å›žè‡ªèº«å¯¹è±¡ï¼Œæ”¯æŒæµå¼ç¼–ç¨‹
     */
    public ByteArray setReadPos(int index) {
        this.readPos = startPoint + index;
        return this;
    }

    /**
     * èŽ·å–å½“å‰è¯»å–ç‚¹
     *
     * @return å½“å‰è¯»å–ç‚¹
     */
    public int getReadPos() {
        return this.readPos - startPoint;
    }

    /**
     * é‡ç½®å½“å‰è¯»å–ç‚¹ä¸ºèµ·å§‹ä¸‹æ ‡ 0
     *
     * @return è¿”å›žè‡ªèº«å¯¹è±¡ï¼Œæ”¯æŒæµå¼ç¼–ç¨‹
     */
    public ByteArray rewindReadPos() {
        return setReadPos(0);
    }

    /**
     * è®¡ç®—è¯»å–ç‚¹ï¼ˆåŒ…æ‹¬å½“å‰ä½ç½®ï¼‰ä¹‹åŽè¿˜å‰©å¤šå°‘å­—èŠ‚
     *
     * @return è¿”å›žå‰©ä½™å­—èŠ‚æ•°
     */
    public int nextBytes() {
        return startPoint + length() - readPos;
    }


    /**
     * å½“å‰è¯»å–ç‚¹ï¼ˆåŒ…æ‹¬å½“å‰ä½ç½®ï¼‰ä¹‹åŽæ˜¯å¦è¿˜å­˜åœ¨ä¸€ä¸ªå­—èŠ‚
     *
     * @see #rewindReadPos()
     */
    public boolean hasNextByte() {
        return nextBytes() >= Byte.BYTES;
    }


    /**
     * å½“å‰è¯»å–ç‚¹ï¼ˆåŒ…æ‹¬å½“å‰ä½ç½®ï¼‰ä¹‹åŽæ˜¯å¦è¿˜å­˜åœ¨ä¸€ä¸ª short
     *
     * @see #rewindReadPos()
     */
    public boolean hasNextShort() {
        return nextBytes() >= Short.BYTES;
    }


    /**
     * å½“å‰è¯»å–ç‚¹ï¼ˆåŒ…æ‹¬å½“å‰ä½ç½®ï¼‰ä¹‹åŽæ˜¯å¦è¿˜å­˜åœ¨ä¸€ä¸ª int
     *
     * @see #rewindReadPos()
     */
    public boolean hasNextInt() {
        return nextBytes() >= Integer.BYTES;
    }


    /**
     * å½“å‰è¯»å–ç‚¹ï¼ˆåŒ…æ‹¬å½“å‰ä½ç½®ï¼‰ä¹‹åŽæ˜¯å¦è¿˜å­˜åœ¨ä¸€ä¸ª long
     *
     * @see #rewindReadPos()
     */
    public boolean hasNextLong() {
        return nextBytes() >= Long.BYTES;
    }

    /**
     * å½“å‰è¯»å–ç‚¹ï¼ˆåŒ…æ‹¬å½“å‰ä½ç½®ï¼‰ä¹‹åŽæ˜¯å¦è¿˜å­˜åœ¨ä¸€ä¸ª double
     *
     * @see #rewindReadPos()
     */
    private boolean hasNextDouble() {
        return nextBytes() >= Double.BYTES;
    }


    /**
     * è¯»å–ä¸‹ä¸€ä¸ª byteï¼Œæ­¤æ–¹æ³•ä¼šå°†è¯»å–ç‚¹å‘åŽç§»åŠ¨
     */
    public byte readByte() {
        if (!hasNextByte())
            throw new NoSuchElementException();
        return byteArray[readPos++];
    }


    /**
     * è¯»å–ä¸‹ä¸€ä¸ª shortï¼Œæ­¤æ–¹æ³•ä¼šå°†è¯»å–ç‚¹å‘åŽç§»åŠ¨
     */
    public short readShort() {
        if (!hasNextShort())
            throw new NoSuchElementException();
        var ans = ByteBuffer.wrap(byteArray, readPos, Short.BYTES).getShort();
        readPos += Short.BYTES;
        return ans;
    }


    /**
     * è¯»å–ä¸‹ä¸€ä¸ª intï¼Œæ­¤æ–¹æ³•ä¼šå°†è¯»å–ç‚¹å‘åŽç§»åŠ¨
     */
    public int readInt() {
        if (!hasNextInt())
            throw new NoSuchElementException();
        var ans = ByteBuffer.wrap(byteArray, readPos, Integer.BYTES).getInt();
        readPos += Integer.BYTES;
        return ans;
    }

    /**
     * è¯»å–ä¸‹ä¸€ä¸ª doubleï¼Œæ­¤æ–¹æ³•ä¼šå°†è¯»å–ç‚¹å‘åŽç§»åŠ¨
     */
    public double readDouble() {
        if (!hasNextDouble())
            throw new NoSuchElementException();
        var ans = ByteBuffer.wrap(byteArray, readPos, Double.BYTES).getDouble();
        readPos += Double.BYTES;
        return ans;
    }

    /**
     * è¯»å–å›ºå®šé•¿åº¦çš„å­—èŠ‚ï¼Œå¹¶å°è£…ä¸ºå­—èŠ‚æ•°ç»„ï¼Œæ­¤æ–¹æ³•ä¼šå°†è¯»å–ç‚¹å‘åŽç§»åŠ¨
     */
    public ByteArray readByteArray(int len) {
        if (nextBytes() < len)
            throw new NoSuchElementException();
        readPos += len;
        return new ByteArray(byteArray, readPos - len, readPos);
    }

    /**
     * è¯»å–ä¸‹ä¸€ä¸ª Stringï¼Œæ­¤æ–¹æ³•ä¼šå°†è¯»å–ç‚¹å‘åŽç§»åŠ¨
     *  <br>ç”±äºŽå­—ç¬¦ä¸²åœ¨ HelloDb æ€»æ˜¯å®šé•¿å­˜å‚¨çš„ï¼Œå› æ­¤æ­¤æ–¹æ³•å°†åºŸå¼ƒï¼Œå­—ç¬¦ä¸²è¯»å–åº”è¯¥æ€»æ˜¯è°ƒç”¨
     *  {@link novadb.storage.Type#parse(ByteArray)} è¯»å–
     * @param length å¾…è¯»å–çš„å­—èŠ‚é•¿åº¦
     * @return è¿”å›žä»¥è¯»å–å‡ºçš„å­—èŠ‚æ•°ç»„æž„é€ çš„å­—ç¬¦ä¸²ï¼ŒæŒ‡å®šä»¥ {@link StandardCharsets#UTF_8} ç¼–ç 
     *
     *
     */
    public String readString(int length) {
        if (nextBytes() < length)
            throw new NoSuchElementException();
        byte[] bytes = new byte[length];
        int idx = 0;
        while (length-- != 0) {
            bytes[idx++] = byteArray[readPos++];
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }


    /**
     * è¯»å–ä¸‹ä¸€ä¸ª longï¼Œæ­¤æ–¹æ³•ä¼šå°†è¯»å–ç‚¹å‘åŽç§»åŠ¨
     */
    public long readLong() {
        if (!hasNextLong())
            throw new NoSuchElementException();
        var ans = ByteBuffer.wrap(byteArray, readPos, Long.BYTES).getLong();
        readPos += Long.BYTES;
        return ans;
    }

    /**
     * ä»Ž start ä½ç½®è¯»å–ä¸€ä¸ª shortï¼Œæ­¤æ–¹æ³•ä¸ä¼šå¯¼è‡´è¯»å–ç‚¹ç§»åŠ¨
     *
     * @param start è¯»å–çš„èµ·å§‹åç§»
     * @return è¯»å–çš„å€¼
     */
    public short readShort(int start) {
        if (start + Short.BYTES > length())
            throw new NoSuchElementException();
        return ByteBuffer.wrap(byteArray, start + startPoint, Short.BYTES).getShort();
    }


    /**
     * ä»Ž start ä½ç½®è¯»å–ä¸€ä¸ª intï¼Œæ­¤æ–¹æ³•ä¸ä¼šå¯¼è‡´è¯»å–ç‚¹ç§»åŠ¨
     *
     * @param start è¯»å–çš„èµ·å§‹åç§»
     * @return è¯»å–çš„å€¼
     */
    public int readInt(int start) {
        if (start + Integer.BYTES > length())
            throw new NoSuchElementException();
        return ByteBuffer.wrap(byteArray, start + startPoint, Integer.BYTES).getInt();
    }


    /**
     * ä»Ž start ä½ç½®è¯»å–ä¸€ä¸ª longï¼Œæ­¤æ–¹æ³•ä¸ä¼šå¯¼è‡´è¯»å–ç‚¹ç§»åŠ¨
     *
     * @param start è¯»å–çš„èµ·å§‹åç§»
     * @return è¯»å–çš„å€¼
     */
    public long readLong(int start) {
        if (start + Long.BYTES > length())
            throw new NoSuchElementException();
        return ByteBuffer.wrap(byteArray, start + startPoint, Long.BYTES).getLong();
    }

    /**
     * ä»Ž start ä½ç½®è¯»å–ä¸€ä¸ª byteï¼Œæ­¤æ–¹æ³•ä¸ä¼šå¯¼è‡´è¯»å–ç‚¹ç§»åŠ¨
     *
     * @param start è¯»å–çš„èµ·å§‹åç§»
     * @return è¯»å–çš„å€¼
     */
    public byte readByte(int start) {
        if (start + 1 > length())
            throw new NoSuchElementException();
        return byteArray[start];
    }


    /**
     * ä»Ž start ä½ç½®è¯»å–ä¸€ä¸ª longï¼Œæ­¤æ–¹æ³•ä¸ä¼šå¯¼è‡´è¯»å–ç‚¹ç§»åŠ¨
     *
     * @param start è¯»å–çš„èµ·å§‹åç§»
     * @return è¯»å–çš„å€¼
     */
    public double readDouble(int start) {
        if (start + Double.BYTES > length())
            throw new NoSuchElementException();
        return ByteBuffer.wrap(byteArray, start + startPoint, Double.BYTES).getDouble();
    }

    /**
     * ä»Ž start å¤„è¯»å–ä¸‹ä¸€ä¸ª Stringï¼Œæ­¤æ–¹æ³•ä¸ä¼šé“ä¸­è¯»å–ç‚¹å‘åŽç§»åŠ¨
     *
     * @param start  è¯»å–èµ·å§‹åç§»
     * @param length å¾…è¯»å–çš„å­—èŠ‚é•¿åº¦
     * @return è¿”å›žä»¥è¯»å–å‡ºçš„å­—èŠ‚æ•°ç»„æž„é€ çš„å­—ç¬¦ä¸²ï¼ŒæŒ‡å®šä»¥ {@link StandardCharsets#UTF_8} ç¼–ç 
     */
    public String readString(int start, int length) {
        if (start + length > length())
            throw new NoSuchElementException();
        byte[] bytes = new byte[length];
        for (int i = 0; i < length; i++) {
            bytes[i] = get(start + i);
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    /**
     * ä»Žæ­¤å­—èŠ‚æ•°ç»„ä¸­æˆªå–éƒ¨åˆ†ä½œä¸ºå…±äº«æ•°ç»„
     *
     * @param fromIndex æˆªå–èµ·å§‹ä½ç½®åŒ…å«åœ¨å†…
     * @param toIndex   æˆªå–çš„ç»ˆæ­¢ä½ç½®ä¸åŒ…å«åœ¨å†…
     * @return è¿”å›žæˆªå–çš„å…±äº«å­—èŠ‚æ•°ç»„ï¼Œå¯¹è¿”å›žæ•°ç»„çš„æ”¹å˜å°†ä¼šååº”åˆ°æ­¤å­—èŠ‚æ•°ç»„ä¸­ï¼Œåä¹‹äº¦ç„¶
     */
    public ByteArray subArray(int fromIndex, int toIndex) {
        return new ByteArray(byteArray, startPoint + fromIndex, startPoint + toIndex);
    }


    /**
     * ä»Žæ­¤å­—èŠ‚æ•°ç»„ä¸­æˆªå–éƒ¨åˆ†ä½œä¸ºå…±äº«æ•°ç»„
     *
     * @param fromIndex æˆªå–èµ·å§‹ä½ç½®åŒ…å«åœ¨å†…
     * @return è¿”å›žæˆªå–çš„å…±äº«å­—èŠ‚æ•°ç»„ï¼Œå¯¹è¿”å›žæ•°ç»„çš„æ”¹å˜å°†ä¼šååº”åˆ°æ­¤å­—èŠ‚æ•°ç»„ä¸­ï¼Œåä¹‹äº¦ç„¶
     */
    public ByteArray subArray(int fromIndex) {
        return new ByteArray(byteArray, startPoint + fromIndex, startPoint + length());
    }




    /**
     * æ¯”è¾ƒä¸¤ä¸ªå­—èŠ‚æ•°ç»„æ˜¯å¦ç›¸ç­‰ï¼Œè¿™å°†ä¸€ä¸€æ¯”è¾ƒæ•°ç»„å…ƒç´ 
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ByteArray array)) {
            return false;
        }
        if (length() != array.length()) {
            return false;
        }
        for (int i = 0; i < length(); i++) {
            if (this.get(i) != array.get(i)) {
                return false;
            }
        }
        return true;
    }

    /**
     * æ¯”è¾ƒä¸¤ä¸ªå­—èŠ‚æ•°ç»„æ˜¯å¦ç›¸ç­‰ï¼Œè¿™å°†ä¸€ä¸€æ¯”è¾ƒæ•°ç»„å…ƒç´ 
     */
    public boolean equals(byte[] bytes) {
        return equals(new ByteArray(byteArray));
    }


    /**
     * è®¾ç½®å†™å…¥æŒ‡é’ˆä½ç½®
     *
     * @param pos å†™å…¥ä½ç½®
     * @return è¿”å›žè‡ªèº«ï¼Œæ”¯æŒæµå¼ç¼–ç¨‹
     */
    public ByteArray setWritePos(int pos) {
        this.writePos = pos + startPoint;
        return this;
    }

    /**
     * è®¾ç½®å†™å…¥æŒ‡é’ˆä½ç½®
     *
     * @return è¿”å›žè‡ªèº«ï¼Œæ”¯æŒæµå¼ç¼–ç¨‹
     */
    public ByteArray rewindWritePos() {
        return setWritePos(0);
    }

    /**
     * å‘å½“å‰å†™å…¥ç‚¹å†™å…¥æ•°æ®ï¼Œå¹¶æŽ¨åŠ¨å†™å…¥ç‚¹ï¼Œ<strong>å¦‚æžœå†™å…¥ä¸‹æ ‡å­˜åœ¨å€¼ï¼Œå†™å…¥æ–°æ•°æ®å°†ç›´æŽ¥è¦†ç›–</strong>
     *
     * @param array å†™å…¥çš„å­—èŠ‚æ•°ç»„
     * @return è¿”å›žè‡ªèº«ï¼Œæ”¯æŒæµå¼ç¼–ç¨‹
     */
    public ByteArray writeByteArray(ByteArray array) {
        update(writePos, array);
        writePos += array.length();
        return this;
    }

    /**
     * å‘å½“å‰å†™å…¥ç‚¹å†™å…¥æ•°æ®ï¼Œå¹¶æŽ¨åŠ¨å†™å…¥ç‚¹ï¼Œ<strong>å¦‚æžœå†™å…¥ä¸‹æ ‡å­˜åœ¨å€¼ï¼Œå†™å…¥æ–°æ•°æ®å°†ç›´æŽ¥è¦†ç›–</strong>
     *
     * @param val å†™å…¥çš„æ•°æ®
     * @return è¿”å›žè‡ªèº«ï¼Œæ”¯æŒæµå¼ç¼–ç¨‹
     */
    public ByteArray writeByte(byte val) {
        return writeByteArray(new ByteArray(val));
    }

    /**
     * å‘å½“å‰å†™å…¥ç‚¹å†™å…¥æ•°æ®ï¼Œå¹¶æŽ¨åŠ¨å†™å…¥ç‚¹ï¼Œ<strong>å¦‚æžœå†™å…¥ä¸‹æ ‡å­˜åœ¨å€¼ï¼Œå†™å…¥æ–°æ•°æ®å°†ç›´æŽ¥è¦†ç›–</strong>
     *
     * @param val å†™å…¥çš„å­—èŠ‚æ•°ç»„
     * @return è¿”å›žè‡ªèº«ï¼Œæ”¯æŒæµå¼ç¼–ç¨‹
     */
    public ByteArray writeShort(short val) {
        return writeByteArray(new ByteArray(val));
    }

    /**
     * å‘å½“å‰å†™å…¥ç‚¹å†™å…¥æ•°æ®ï¼Œå¹¶æŽ¨åŠ¨å†™å…¥ç‚¹ï¼Œ<strong>å¦‚æžœå†™å…¥ä¸‹æ ‡å­˜åœ¨å€¼ï¼Œå†™å…¥æ–°æ•°æ®å°†ç›´æŽ¥è¦†ç›–</strong>
     *
     * @param val å†™å…¥çš„å­—èŠ‚æ•°ç»„
     * @return è¿”å›žè‡ªèº«ï¼Œæ”¯æŒæµå¼ç¼–ç¨‹
     */
    public ByteArray writeDouble(double val) {
        return writeByteArray(new ByteArray(val));
    }

    /**
     * å‘å½“å‰å†™å…¥ç‚¹å†™å…¥æ•°æ®ï¼Œå¹¶æŽ¨åŠ¨å†™å…¥ç‚¹ï¼Œ<strong>å¦‚æžœå†™å…¥ä¸‹æ ‡å­˜åœ¨å€¼ï¼Œå†™å…¥æ–°æ•°æ®å°†ç›´æŽ¥è¦†ç›–</strong>
     *
     * @param val å†™å…¥çš„å­—èŠ‚æ•°ç»„
     * @return è¿”å›žè‡ªèº«ï¼Œæ”¯æŒæµå¼ç¼–ç¨‹
     */
    public ByteArray writeInt(int val) {
        return writeByteArray(new ByteArray(val));
    }


    /**
     * å‘å½“å‰å†™å…¥ç‚¹å†™å…¥æ•°æ®ï¼Œå¹¶æŽ¨åŠ¨å†™å…¥ç‚¹ï¼Œ<strong>å¦‚æžœå†™å…¥ä¸‹æ ‡å­˜åœ¨å€¼ï¼Œå†™å…¥æ–°æ•°æ®å°†ç›´æŽ¥è¦†ç›–</strong>
     *
     * @param val å†™å…¥çš„å­—èŠ‚æ•°ç»„
     * @return è¿”å›žè‡ªèº«ï¼Œæ”¯æŒæµå¼ç¼–ç¨‹
     */
    public ByteArray writeLong(long val) {
        return writeByteArray(new ByteArray(val));
    }


    /**
     * å‘å½“å‰å†™å…¥ç‚¹å†™å…¥æ•°æ®ï¼Œå¹¶æŽ¨åŠ¨å†™å…¥ç‚¹ï¼Œ<strong>å¦‚æžœå†™å…¥ä¸‹æ ‡å­˜åœ¨å€¼ï¼Œå†™å…¥æ–°æ•°æ®å°†ç›´æŽ¥è¦†ç›–</strong><br>
     * ç”±äºŽå­—ç¬¦ä¸²åœ¨ HelloDb æ€»æ˜¯å®šé•¿å­˜å‚¨çš„ï¼Œå­—ç¬¦ä¸²éœ€è¦ç”± {@link StringField#serialized()} å†™å…¥è€Œä¸èƒ½ç›´æŽ¥å†™å…¥
     * @param val å†™å…¥çš„å­—èŠ‚æ•°ç»„
     * @return è¿”å›žè‡ªèº«ï¼Œæ”¯æŒæµå¼ç¼–ç¨‹
     */
    public ByteArray writeString(String val) {
        return writeByteArray(new ByteArray(val));
    }


    @Override
    public ByteArray clone() throws CloneNotSupportedException {
        ByteArray clone = (ByteArray) super.clone();
        return new ByteArray(clone);
    }


    public int getWritePos() {
        return writePos - startPoint;
    }
}

