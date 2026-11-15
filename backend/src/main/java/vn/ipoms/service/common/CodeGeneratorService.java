package vn.ipoms.service.common;

import vn.ipoms.entity.enums.CodeType;

/**
 * Business codes taken from the shared code_sequence counters (docs/code-rules.md). Must run
 * inside the transaction that saves the record, so a rollback also gives the seq back.
 */
public interface CodeGeneratorService {

    /**
     * Next "{Period}-{Seq}" of a code type, e.g. "2611-001". Used as is by codes whose format
     * the caller builds, such as the order code.
     */
    String nextPeriodSeq(CodeType type);

    /** Next "{Prefix}-{Period}-{Seq}" of a code type with a prefix, e.g. "CR-2611-001". */
    String nextCode(CodeType type);
}
