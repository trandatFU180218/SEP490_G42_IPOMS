/**
 * RX order submission (UC-DE-01): one component per job of the submit flow, called by RxOrderServiceImpl
 * for submit, warranty order and resubmission of a returned order. Header, line checks, technical limit, items and prices,
 * discount / credit holds, photos.
 */
package vn.ipoms.service.order.submit;
