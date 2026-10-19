package vn.ipoms.mapper;

import org.mapstruct.MapperConfig;
import org.mapstruct.MappingConstants;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

/**
 * Shared settings for every mapper: {@code @Mapper(config = MapStructConfig.class)}.
 * <ul>
 *   <li>Spring bean, so mappers can be injected into services.</li>
 *   <li>Unmapped target fields are errors, so a new entity field is never copied by accident.</li>
 *   <li>updateEntity(...) skips null request fields (partial update).</li>
 * </ul>
 */
@MapperConfig(
        componentModel = MappingConstants.ComponentModel.SPRING,
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE
)
public interface MapStructConfig {
}
