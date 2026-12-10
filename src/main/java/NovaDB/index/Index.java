package novadb.index;

import novadb.exception.DbException;
import novadb.execution.Predicate;
import novadb.storage.Field;
import novadb.storage.RecordId;
import novadb.transaction.TransactionId;

import java.io.IOException;
import java.util.List;

/**
 * @Author happysnaker
 * @Date 2022/11/21
 * @Email happysnaker@foxmail.com
 */
public interface Index {
    /**
     * å‘ç´¢å¼•ä¸­æ’å…¥ä¸€ä¸ªæ¡ç›®
     *
     * @param tid
     * @param key      é”®
     * @param recordId æŒ‡å‘è¡Œè®°å½•çš„ ID
     */
    void insert(TransactionId tid, Field key, RecordId recordId) throws DbException, IOException;

    /**
     * åˆ é™¤æŒ‡å®šçš„æ¡ç›®
     *
     * @param tid
     * @param key      é”®
     * @param recordId æŒ‡å®šçš„æ¡ç›®
     */
    void delete(TransactionId tid, Field key, RecordId recordId) throws DbException;

    /**
     * æŸ¥æ‰¾ç¬¦åˆæ¡ä»¶çš„æ¡ç›®
     *
     * @param tid
     * @param op      æ“ä½œç¬¦ï¼Œå…è®¸ä¸ºç©ºï¼Œä¸ºç©ºåˆ™å…¨è¡¨æ‰«æ
     * @param operand æ“ä½œæ•°ï¼Œå…è®¸ä¸ºç©ºï¼Œä¸ºç©ºåˆ™å…¨è¡¨æ‰«æ
     * @return è¿”å›žæŒ‡å®šçš„æ¡ç›®
     */
    List<RecordId> search(TransactionId tid, Predicate.Op op, Field operand) throws DbException;
}

