package vn.ipoms.service.dealer.impl;

import java.util.List;
import java.util.Optional;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.EmployeeHasDealerRepository;
import vn.ipoms.service.dealer.DealerService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DealerServiceImpl implements DealerService {

    private final DealerRepository dealerRepository;
    private final BranchRepository branchRepository;
    private final EmployeeHasDealerRepository employeeHasDealerRepository;

    @Override
    public Dealer getDealer(Long dealerId) {
        return dealerRepository.findById(dealerId)
                .orElseThrow(() -> new ResourceNotFoundException("Dealer", dealerId));
    }

    @Override
    public Branch getBranchOfDealer(Long branchId, Long dealerId) {
        return branchRepository.findByIdAndDealerId(branchId, dealerId)
                .orElseThrow(() -> new ResourceNotFoundException("Branch", branchId));
    }

    @Override
    public List<Long> getAssignedDealerIds(Long userId) {
        return employeeHasDealerRepository.findActiveDealerIdsByUserId(userId);
    }

    @Override
    public boolean isAssignedToSales(Long userId, Long dealerId) {
        return employeeHasDealerRepository.existsActiveAssignment(userId, dealerId);
    }

    @Override
    public Optional<Employee> findSalesInCharge(Long dealerId) {
        return employeeHasDealerRepository.findActiveSalesByDealerId(dealerId);
    }
}
