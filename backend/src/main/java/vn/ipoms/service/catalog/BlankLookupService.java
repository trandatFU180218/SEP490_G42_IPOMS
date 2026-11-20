package vn.ipoms.service.catalog;

import java.util.List;
import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.catalog.BlankFilter;
import vn.ipoms.dto.response.catalog.BlankSuggestionResponse;

public interface BlankLookupService {
    List<BlankSuggestionResponse> suggestions(Long lensId);
    PageResponse<BlankSuggestionResponse> search(BlankFilter filter, Pageable pageable);
}
