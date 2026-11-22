package vn.ipoms.service.warranty.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.enums.DeliveryStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.warranty.WarrantyTicket;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.warranty.WarrantyTicketService;


@Service
@RequiredArgsConstructor
public class WarrantyTicketServiceImpl implements WarrantyTicketService {

    private final WarrantyTicketRepository warrantyTicketRepository;
    private final RxOrderRepository rxOrderRepository;
    private final CodeGeneratorService codeGeneratorService;
    private final DeliveryItemRepository deliveryItemRepository;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public WarrantyTicket createWarrantyTicket(
            Long rxOrderId, WarrantyTicketSource source, Long createdByUserId) {
        if (source == WarrantyTicketSource.MANUAL) {
            return createManualWarrantyTicket(rxOrderId, createdByUserId);
        }

        RxOrder order = lockOrderWithoutTicket(rxOrderId);
        return saveTicket(order, WarrantyTicketSource.AUTO, createdByUserId);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public WarrantyTicket createManualWarrantyTicket(Long rxOrderId, Long csUserId) {
        if (csUserId == null) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }

        RxOrder order = lockOrderWithoutTicket(rxOrderId);
        if (!OrderStatusCode.SUCCESS_DELIVERY.name().equals(order.getOrderStatus().getCode())
                || order.getWarrantyRequest() != null) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        if (deliveryItemRepository
                .findLatestSuccessfulDeliveryAt(rxOrderId, DeliveryStatus.SUCCESS)
                .orElse(order.getDeliveredDate()) == null) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        return saveTicket(order, WarrantyTicketSource.MANUAL, csUserId);
    }

    private RxOrder lockOrderWithoutTicket(Long rxOrderId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalseForUpdate(rxOrderId)
                .orElseThrow(ResourceNotFoundException::new);

        if (warrantyTicketRepository.existsByRxOrderId(rxOrderId)) {
            throw new AppException(ErrorCode.WARRANTY_TICKET_EXISTS);
        }
        return order;
    }

    private WarrantyTicket saveTicket(
            RxOrder order, WarrantyTicketSource source, Long createdByUserId) {
        return warrantyTicketRepository.save(WarrantyTicket.builder()
                .ticketCode(codeGeneratorService.generateWarrantyTicketCode())
                .rxOrder(order)
                .source(source)
                .createdBy(createdByUserId)
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WarrantyTicket> searchTickets(Specification<WarrantyTicket> spec, Pageable pageable) {
        return warrantyTicketRepository.findAll(spec, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public WarrantyTicket getTicketDetail(Long ticketId) {
        return warrantyTicketRepository.findById(ticketId)
                .orElseThrow(ResourceNotFoundException::new);
    }

    @Override
    @Transactional
    public void cancelTicket(Long ticketId, Long csUserId) {
        WarrantyTicket ticket = warrantyTicketRepository.findById(ticketId)
                .orElseThrow(ResourceNotFoundException::new);

        warrantyTicketRepository.delete(ticket);
    }
}
