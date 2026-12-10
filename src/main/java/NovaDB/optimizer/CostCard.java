package novadb.optimizer;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * @Author happysnaker
 * @Date 2022/11/26
 * @Email happysnaker@foxmail.com
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CostCard {
    /** æœ€ä¼˜å­è®¡åˆ’çš„IOæˆæœ¬*/
    public double cost;
    /** æœ€ä¼˜å­è®¡åˆ’çš„åŸºæ•° */
    public int card;
    /** æœ€ä¼˜å­è®¡åˆ’ */
    public List<LogicalJoinNode> plan;
}

