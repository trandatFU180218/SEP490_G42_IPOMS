package vn.ipoms.entity.production;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.account.Employee;

import java.time.LocalDateTime;

/**
 * Worker who performed a process step, with start / end time (basis for KPI).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "employee_has_process")
public class EmployeeHasProcess {

    @EmbeddedId
    private EmployeeHasProcessId id;

    @MapsId("employeeId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_idemployee")
    private Employee employee;

    @MapsId("processId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "process_idprocess")
    private Process process;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;
}
