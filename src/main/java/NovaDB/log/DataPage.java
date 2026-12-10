package novadb.log;

import novadb.storage.Page;
import novadb.storage.PageId;

/**
 * ç»§æ‰¿æ­¤æŽ¥å£æ„å‘³ç€ <strong>é¡µå°†å—é‡åšæ—¥å¿—ã€æ£€æŸ¥ç‚¹æœºåˆ¶ç®¡æŽ§</strong>
 *
 * @Author happysnaker
 * @Date 2022/11/29
 * @Email happysnaker@foxmail.com
 */
public interface DataPage {
    /**
     * è®¾ç½®æ­¤é¡µé¢çš„ LSN
     *
     * @param lsn å¾…è®¾ç½®çš„ LSNï¼Œå¦‚æžœå‚æ•°ç»™å®šçš„ lsn æ²¡æœ‰é¡µåŽŸæ¥çš„å¤§ï¼Œåˆ™ä»€ä¹ˆä¹Ÿä¸åš
     */
    void setLsn(long lsn);


    /**
     * èŽ·å–é¡µé¢ä¸Šçš„ LSN
     *
     * @return LSN
     */
    long getLsn();


    /**
     * èŽ·å–ç¬¬ä¸€æ¬¡å°†æ­¤é¡µé¢å¼„è„æ—¶çš„ LSN
     * @return ç¬¬ä¸€æ¬¡å°†æ­¤é¡µé¢å¼„è„æ—¶çš„ LSN
     */
    long getFirstDirtyLsn();

    /**
     * è®¾ç½®é¡µé¢æ˜¯å¦å¼„è„ï¼Œå¦‚æžœæ­¤å‰é¡µé¢éžè„ï¼Œåˆ™æ­¤æ¬¡å¼„è„é¡»è®°å½•ä¸‹å½“å‰ LSN
     *
     * @param dirty è„
     */
    void markDirty(boolean dirty);

    /**
     * @return é¡µé¢æ˜¯å¦ä¸ºè„é¡µ
     */
    boolean isDirty();

    /**
     * èŽ·å–æ­¤é¡µé¢çš„ ID
     * @return
     */
    PageId getPageId();
}

