package com.shahbazcom.sales.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "customer_addresses")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(of = "id")
public class CustomerAddress extends Auditable {

    @Id
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(name = "address_type", nullable = false, length = 30)
    private String addressType = "BUSINESS";

    @Column(nullable = false, length = 255)
    private String line1;

    @Column(length = 255)
    private String line2;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String state;

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @Column(length = 100)
    private String country;

    // Named defaultAddress (not isDefault) to avoid Lombok's is-prefix stripping quirk
    // (a field literally named isDefault would get getter isDefault()/setter setDefault()).
    @Column(name = "is_default", nullable = false)
    private boolean defaultAddress = false;
}
