package vn.ipoms.service.order;

/** Generates RX order codes (GBR-CM-16). */
public interface OrderCodeService {

    /**
     * Returns {dealerCode}[_{branchCode}][-{sourceCode}]-{YYMM}-{Seq}. Seq counts the orders of
     * the whole factory in the month (3 digits) and restarts at 001 on day 1. Must run in the
     * caller's transaction: the sequence row stays locked until the order is saved.
     *
     * @param branchCode null when the order has no branch
     * @param sourceCode Sales code when a Sales creates the order, null for a dealer account
     */
    String nextOrderCode(String dealerCode, String branchCode, String sourceCode);
}
