package com.shahbazcom.sales.domain.model;

import com.shahbazcom.sales.domain.model.enums.CustomerStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "customers")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(of = "id")
public class Customer extends Auditable {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "customer_code", nullable = false, unique = true, length = 30)
    private String customerCode;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "contact_person", length = 200)
    private String contactPerson;

    @Column(length = 30)
    private String mobile;

    @Column(name = "whatsapp_number", length = 30)
    private String whatsappNumber;

    @Column(length = 255)
    private String email;

    @Column(name = "tax_registration_no", length = 100)
    private String taxRegistrationNo;

    @Column(name = "opening_balance", nullable = false)
    private BigDecimal openingBalance = BigDecimal.ZERO;

    @Column(name = "credit_limit", nullable = false)
    private BigDecimal creditLimit = BigDecimal.ZERO;

    @Column(name = "payment_terms_days", nullable = false)
    private int paymentTermsDays = 0;

    // EAGER: CustomerDtoMapper reads assignedSalesman.getFullName() outside any Hibernate
    // session (open-in-view is disabled) - same reasoning as User.roles/Role.permissions.
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "assigned_salesman_id")
    private User assignedSalesman;

    @Column(name = "outstanding_balance", nullable = false)
    private BigDecimal outstandingBalance = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CustomerStatus status = CustomerStatus.ACTIVE;

    @Version
    private long version;
}
