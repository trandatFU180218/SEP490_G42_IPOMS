package vn.ipoms.service.catalog.impl;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.catalog.LensProductResponse;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.mapper.catalog.LensProductMapper;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.service.catalog.LensProductService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LensProductServiceImpl implements LensProductService {

    private final LensProductRepository lensProductRepository;
    private final LensProductMapper lensProductMapper;

    /** One query: the entity graph of the repository fetches every relation shown. */
    @Override
    public List<LensProductResponse> getLensProducts() {
        return lensProductRepository.findByStatusOrderByNameDaisyAsc(LensProductStatus.ACTIVE).stream()
                .map(lensProductMapper::toResponse)
                .toList();
    }
}
