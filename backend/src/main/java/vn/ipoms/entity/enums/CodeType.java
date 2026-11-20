package vn.ipoms.entity.enums;

/**
 * Values of code_sequence.code_type; stored as the name (EnumType.STRING) and kept in sync with the CHECK constraint.
 * Each value owns one counter per period. Rules: docs/code-rules.md.
 * The constant is the counter key. Approval requests use AP so their printed code matches
 * the MySQL V11 constraint; AR remains reserved for AR-coat batches.
 */
public enum CodeType {
    /** rx_order.order_code; format built by the order service, not by prefix. */
    ORDER(null, "yyMM", 3),
    /** credit_request: CR-YYMM-Seq. */
    CR("CR", "yyMM", 3),
    /** approval_request: AP-YYMM-Seq. */
    AP("AP", "yyMM", 3),
    /** payment_request: PR-YYMM-Seq; transfer content PR{YYMM}{Seq} {DealerCode}. */
    PR("PR", "yyMM", 3),
    /** warranty_ticket: WT-YYMM-Seq. */
    WT("WT", "yyMM", 3),
    /** warranty_request: WR-YYMM-Seq. */
    WR("WR", "yyMM", 3),
    /** delivery.shipment_no: SH-YYMM-Seq. */
    SH("SH", "yyMM", 3),
    /** coating_batch at stage 3 (Hard Coat): HC-YYMMDD-Seq, counted per day. */
    HC("HC", "yyMMdd", 2),
    /** coating_batch at stage 4 (AR Coat): AR-YYMMDD-Seq, counted per day. */
    AR("AR", "yyMMdd", 2);

    private final String prefix;
    private final String periodPattern;
    private final int minSeqDigits;

    CodeType(String prefix, String periodPattern, int minSeqDigits) {
        this.prefix = prefix;
        this.periodPattern = periodPattern;
        this.minSeqDigits = minSeqDigits;
    }

    public String getPrefix() { return prefix; }

    /** DateTimeFormatter pattern of code_sequence.period, in Vietnam time. */
    public String getPeriodPattern() { return periodPattern; }

    /** Seq is zero-padded to this width and grows past it (001 … 999, 1000). */
    public int getMinSeqDigits() { return minSeqDigits; }
}
