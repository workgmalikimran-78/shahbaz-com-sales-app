package com.shahbazcom.sales.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "inventory")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(of = "id")
public class Inventory extends Auditable {

    @Id
    @UuidGenerator
    private UUID id;

    // EAGER: InventoryDtoMapper reads product.getName()/warehouse.getName() outside any
    // Hibernate session (open-in-view is disabled) - same reasoning as User.roles.
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(name = "quantity_on_hand", nullable = false)
    private BigDecimal quantityOnHand = BigDecimal.ZERO;

    @Column(name = "reserved_quantity", nullable = false)
    private BigDecimal reservedQuantity = BigDecimal.ZERO;

    @Version
    private long version;

    public BigDecimal availableQuantity() {
        return quantityOnHand.subtract(reservedQuantity);
    }
}
