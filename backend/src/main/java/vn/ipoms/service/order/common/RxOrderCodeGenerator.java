package vn.ipoms.service.order.common;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.entity.enums.OrderSource;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.service.common.CodeGeneratorService;

/** Order codes of RX orders; the running number comes from code_sequence (factory-wide). */
@Component
@RequiredArgsConstructor
public class RxOrderCodeGenerator {

    private final CodeGeneratorService codeGeneratorService;
    private final RxOrderRepository rxOrderRepository;

    /** {DealerCode}[_{BranchCode}][-{EmployeeCode}]-{YYMM}-{Seq}; employee code only when a Sales placed it. */
    public String generate(RxOrder order) {
        StringBuilder code = new StringBuilder(order.getDealer().getDealerCode());
        if (order.getBranch() != null) {
            code.append('_').append(order.getBranch().getBranchCode());
        }
        if (order.getOrderSource() == OrderSource.SALES) {
            code.append('-').append(order.getSalesEmployee().getEmployeeCode());
        }
        return code.append('-').append(codeGeneratorService.nextPeriodSeq(CodeType.ORDER)).toString();
    }

    /** {OriginalCode}-BH for the first warranty order, then -BH2, -BH3... */
    public String generateWarranty(RxOrder originalOrder) {
        String prefix = originalOrder.getOrderCode() + "-BH";
        long highestNumber = 0;
        for (String code : rxOrderRepository
                .findWarrantyOrderCodesByOriginalOrderId(originalOrder.getId())) {
            if (prefix.equals(code)) {
                highestNumber = Math.max(highestNumber, 1);
            } else if (code != null && code.startsWith(prefix)) {
                String suffix = code.substring(prefix.length());
                if (suffix.matches("[1-9][0-9]*")) {
                    highestNumber = Math.max(highestNumber, Long.parseLong(suffix));
                }
            }
        }
        return highestNumber == 0 ? prefix : prefix + (highestNumber + 1);
    }
}
