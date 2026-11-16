package vn.ipoms.service.warranty.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.warranty.WarrantyTicket;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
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

    @Override
    @Transactional
    public WarrantyTicket createWarrantyTicket(Long rxOrderId, WarrantyTicketSource source, Long createdByUserId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(rxOrderId)
                .orElseThrow(ResourceNotFoundException::new);

        if (warrantyTicketRepository.findByRxOrderId(rxOrderId).isPresent()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Warranty ticket already exists for order: " + rxOrderId);
        }

        String ticketCode = codeGeneratorService.generateWarrantyTicketCode();

        WarrantyTicket ticket = WarrantyTicket.builder()
                .ticketCode(ticketCode)
                .rxOrder(order)
                .source(source != null ? source : WarrantyTicketSource.AUTO)
                .createdBy(createdByUserId)
                .build();

        return warrantyTicketRepository.save(ticket);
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
