package vn.ipoms.entity.production;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@Embeddable
public class EmployeeHasProcessId implements Serializable {

    @Column(name = "employee_idemployee")
    private Long employeeId;

    @Column(name = "process_idprocess")
    private Long processId;
}
