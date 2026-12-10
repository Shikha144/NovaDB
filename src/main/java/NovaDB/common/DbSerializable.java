package novadb.common;

import java.io.Serializable;

/**
 * @Author happysnaker
 * @Date 2022/11/16
 * @Email happysnaker@foxmail.com
 */
public interface DbSerializable extends Serializable {
    /**
     * å°†è‡ªèº«è½¬æ¢ä¸ºåœ¨æ–‡ä»¶ä¸­å­˜å‚¨çš„äºŒè¿›åˆ¶å­—èŠ‚æ•°ç»„æ ¼å¼
     * @return å®šé•¿çš„äºŒè¿›åˆ¶æ•°ç»„
     */
    ByteArray serialized();
}

