/**
 * Service-level audit annotation/aspect and Hibernate Envers revision metadata.
 * Mutations declare {@link vn.ipoms.audit.Auditable}; the aspect supplies the mandatory
 * reason while Envers persists actor, IP and before/after state.
 */
package vn.ipoms.audit;
