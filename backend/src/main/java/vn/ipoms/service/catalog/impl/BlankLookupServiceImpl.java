package vn.ipoms.service.catalog.impl;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.catalog.BlankFilter;
import vn.ipoms.dto.response.catalog.BlankSuggestionResponse;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.repository.catalog.BlankSpecification;
import vn.ipoms.service.catalog.BlankLookupService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly=true)
public class BlankLookupServiceImpl implements BlankLookupService {
    private final BlankRepository repository;
    @Override public List<BlankSuggestionResponse> suggestions(Long lensId){return repository.findCompatibleBlanks(lensId).stream().map(BlankSuggestionResponse::from).toList();}
    @Override public PageResponse<BlankSuggestionResponse> search(BlankFilter filter,Pageable pageable){return PageResponse.from(repository.findAll(BlankSpecification.from(filter),pageable),BlankSuggestionResponse::from);}
}
