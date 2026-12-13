package com.shahbazcom.sales.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shahbazcom.sales.application.event.InvoicePostedEvent;
import com.shahbazcom.sales.application.event.LowStockEvent;
import com.shahbazcom.sales.application.exception.InsufficientStockException;
import com.shahbazcom.sales.application.exception.InvalidSaleStateException;
import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.model.CustomerLedger;
import com.shahbazcom.sales.domain.model.Inventory;
import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.model.OutboxEvent;
import com.shahbazcom.sales.domain.model.Product;
import com.shahbazcom.sales.domain.model.Sale;
import com.shahbazcom.sales.domain.model.SaleItem;
import com.shahbazcom.sales.domain.model.StockMovement;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.Warehouse;
import com.shahbazcom.sales.domain.model.enums.InvoiceStatus;
import com.shahbazcom.sales.domain.model.enums.LedgerEntryType;
import com.shahbazcom.sales.domain.model.enums.SaleStatus;
import com.shahbazcom.sales.domain.model.enums.StockMovementType;
import com.shahbazcom.sales.domain.repository.CustomerLedgerRepository;
import com.shahbazcom.sales.domain.repository.CustomerRepository;
import com.shahbazcom.sales.domain.repository.InventoryRepository;
import com.shahbazcom.sales.domain.repository.InvoiceRepository;
import com.shahbazcom.sales.domain.repository.OutboxEventRepository;
import com.shahbazcom.sales.domain.repository.ProductRepository;
import com.shahbazcom.sales.domain.repository.SaleRepository;
import com.shahbazcom.sales.domain.repository.SaleRepositoryCustom;
import com.shahbazcom.sales.domain.repository.SaleSearchCriteria;
import com.shahbazcom.sales.domain.repository.SalesSummary;
import com.shahbazcom.sales.domain.repository.StockMovementRepository;
import com.shahbazcom.sales.domain.repository.UserRepository;
import com.shahbazcom.sales.domain.repository.WarehouseRepository;
import com.shahbazcom.sales.domain.service.SalesNumberGenerator;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The critical sales transaction workflow (see docs/ARCHITECTURE.md §6): validate stock and
 * pricing server-side -> calculate discount/tax/total -> create sale -> post invoice ->
 * update stock -> update customer ledger, all inside one atomic transaction. Notifications/
 * WhatsApp/email/PDF generation (Phase 7) are deliberately NOT called from here - those go
 * through the transactional outbox so this transaction never depends on an external call
 * succeeding.
 */
@Service
public class SalesApplicationService {

    private final SaleRepository saleRepository;
    private final SaleRepositoryCustom saleSearchRepository;
    private final InvoiceRepository invoiceRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository stockMovementRepository;
    private final CustomerLedgerRepository customerLedgerRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final SalesNumberGenerator salesNumberGenerator;
    private final AuditorAware<UUID> auditorAware;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    public SalesApplicationService(
            SaleRepository saleRepository,
            SaleRepositoryCustom saleSearchRepository,
            InvoiceRepository invoiceRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            WarehouseRepository warehouseRepository,
            InventoryRepository inventoryRepository,
            StockMovementRepository stockMovementRepository,
            CustomerLedgerRepository customerLedgerRepository,
            OutboxEventRepository outboxEventRepository,
            SalesNumberGenerator salesNumberGenerator,
            AuditorAware<UUID> auditorAware,
            ObjectMapper objectMapper,
            ApplicationEventPublisher eventPublisher) {
        this.saleRepository = saleRepository;
        this.saleSearchRepository = saleSearchRepository;
        this.invoiceRepository = invoiceRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.inventoryRepository = inventoryRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.customerLedgerRepository = customerLedgerRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.salesNumberGenerator = salesNumberGenerator;
        this.auditorAware = auditorAware;
        this.objectMapper = objectMapper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Sale createDraft(CreateSaleCommand command) {
        if (command.idempotencyKey() != null) {
            var existing = saleRepository.findByIdempotencyKey(command.idempotencyKey());
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        Customer customer = resolveCustomer(command.customerId());
        User salesman = userRepository
                .findById(command.salesmanId())
                .orElseThrow(() -> new ResourceNotFoundException("user", command.salesmanId()));

        Sale sale = new Sale();
        sale.setCustomer(customer);
        sale.setSalesman(salesman);
        sale.setIdempotencyKey(command.idempotencyKey());
        sale.setClientTransactionId(command.clientTransactionId());
        sale.setOriginalCreatedAt(command.originalCreatedAt());
        sale.setVehicleNo(command.vehicleNo());
        sale.setReferenceNo(command.referenceNo());
        sale.setComments(command.comments());
        sale.setCartageAmount(command.cartageAmount() == null ? BigDecimal.ZERO : command.cartageAmount());

        applyItems(sale, command.items());

        return saleRepository.save(sale);
    }

    @Transactional
    public Sale updateDraft(UUID saleId, CreateSaleCommand command) {
        Sale sale = getById(saleId);
        if (!sale.isDraft()) {
            throw new InvalidSaleStateException(
                    "Sale " + saleId + " is " + sale.getStatus() + ", only a DRAFT sale can be edited.");
        }

        Customer customer = resolveCustomer(command.customerId());
        sale.setCustomer(customer);
        sale.setVehicleNo(command.vehicleNo());
        sale.setReferenceNo(command.referenceNo());
        sale.setComments(command.comments());
        sale.setCartageAmount(command.cartageAmount() == null ? BigDecimal.ZERO : command.cartageAmount());

        applyItems(sale, command.items());

        return saleRepository.save(sale);
    }

    @Transactional
    public void deleteDraft(UUID saleId) {
        Sale sale = getById(saleId);
        if (!sale.isDraft()) {
            throw new InvalidSaleStateException(
                    "Sale " + saleId + " is " + sale.getStatus() + ", only a DRAFT sale can be deleted.");
        }
        // sale_items has ON DELETE CASCADE (see V4 migration) so this removes the line items too.
        saleRepository.deleteById(saleId);
    }

    /**
     * Shared by createDraft/updateDraft - replaces the sale's line items wholesale (orphanRemoval
     * on Sale.items cascades the delete of whatever was there before) and recomputes
     * subtotal/discountTotal/taxTotal/grandTotal from the product catalog, same as createDraft
     * always has: pricing is NEVER trusted from the request, only resolved server-side here.
     */
    private void applyItems(Sale sale, List<CreateSaleItemCommand> itemCommands) {
        sale.getItems().clear();

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal discountTotal = BigDecimal.ZERO;
        BigDecimal taxTotal = BigDecimal.ZERO;

        for (CreateSaleItemCommand itemCommand : itemCommands) {
            Product product = productRepository
                    .findById(itemCommand.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("product", itemCommand.productId()));

            BigDecimal unitPrice = product.getSalePrice();
            BigDecimal quantity = itemCommand.quantity();
            BigDecimal discount = itemCommand.discountAmount() == null ? BigDecimal.ZERO : itemCommand.discountAmount();
            BigDecimal lineSubtotal = unitPrice.multiply(quantity).subtract(discount);
            BigDecimal taxAmount = lineSubtotal
                    .multiply(product.getTaxRatePercent())
                    .divide(BigDecimal.valueOf(100));
            BigDecimal lineTotal = lineSubtotal.add(taxAmount);

            SaleItem item = new SaleItem();
            item.setProduct(product);
            item.setQuantity(quantity);
            item.setUnitPrice(unitPrice);
            item.setDiscountAmount(discount);
            item.setTaxAmount(taxAmount);
            item.setLineTotal(lineTotal);
            sale.addItem(item);

            subtotal = subtotal.add(unitPrice.multiply(quantity));
            discountTotal = discountTotal.add(discount);
            taxTotal = taxTotal.add(taxAmount);
        }

        BigDecimal cartageAmount = sale.getCartageAmount() == null ? BigDecimal.ZERO : sale.getCartageAmount();
        sale.setSubtotal(subtotal);
        sale.setDiscountTotal(discountTotal);
        sale.setTaxTotal(taxTotal);
        sale.setGrandTotal(subtotal.subtract(discountTotal).add(taxTotal).add(cartageAmount));
    }

    private Customer resolveCustomer(UUID customerId) {
        return customerRepository
                .findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("customer", customerId));
    }

    public Sale getById(UUID id) {
        return saleRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("sale", id));
    }

    public Page<Sale> list(
            UUID salesmanId,
            SaleStatus status,
            Instant from,
            Instant to,
            String saleNumberPrefix,
            Pageable pageable) {
        boolean noFilters = salesmanId == null
                && status == null
                && from == null
                && to == null
                && (saleNumberPrefix == null || saleNumberPrefix.isBlank());
        if (noFilters) {
            return saleRepository.findAll(pageable);
        }
        return saleSearchRepository.search(new SaleSearchCriteria(salesmanId, status, from, to, saleNumberPrefix), pageable);
    }

    public SalesSummary summary(UUID salesmanId, Instant from, Instant to) {
        return saleSearchRepository.summarize(salesmanId, from, to);
    }

    @Transactional
    public Sale postSale(UUID saleId) {
        Sale sale = getById(saleId);
        if (!sale.isDraft()) {
            throw new InvalidSaleStateException(
                    "Sale " + saleId + " is " + sale.getStatus() + ", only a DRAFT sale can be posted.");
        }

        Warehouse warehouse = warehouseRepository
                .findByDefaultWarehouseTrue()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No default warehouse is configured - an admin must mark one warehouse as default before sales can be posted."));

        // Stock validation + decrement happens before anything else is committed to - if any
        // line is short on stock, the whole post fails and nothing changes (atomicity).
        for (SaleItem item : sale.getItems()) {
            Inventory inventory = inventoryRepository
                    .findByProductIdAndWarehouseId(item.getProduct().getId(), warehouse.getId())
                    .orElseThrow(() -> new InsufficientStockException(BigDecimal.ZERO, item.getQuantity()));
            BigDecimal remaining = inventory.getQuantityOnHand().subtract(item.getQuantity());
            if (remaining.signum() < 0) {
                throw new InsufficientStockException(inventory.getQuantityOnHand(), item.getQuantity());
            }
            inventory.setQuantityOnHand(remaining);
            inventoryRepository.save(inventory);

            if (remaining.compareTo(item.getProduct().getMinStockLevel()) <= 0) {
                eventPublisher.publishEvent(new LowStockEvent(
                        item.getProduct().getId(),
                        item.getProduct().getName(),
                        warehouse.getName(),
                        remaining,
                        item.getProduct().getMinStockLevel()));
            }

            StockMovement movement = new StockMovement();
            movement.setProduct(item.getProduct());
            movement.setWarehouse(warehouse);
            movement.setMovementType(StockMovementType.SALE);
            movement.setQuantity(item.getQuantity().negate());
            movement.setReferenceType("SALE");
            movement.setReferenceId(sale.getId());
            movement.setCreatedBy(auditorAware.getCurrentAuditor().orElse(null));
            stockMovementRepository.save(movement);
        }

        sale.setSaleNumber(salesNumberGenerator.nextSaleNumber());
        sale.setStatus(SaleStatus.POSTED);
        sale.setPostedAt(Instant.now());
        Sale postedSale = saleRepository.save(sale);

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(salesNumberGenerator.nextInvoiceNumber());
        invoice.setSale(postedSale);
        invoice.setCustomer(postedSale.getCustomer());
        invoice.setStatus(InvoiceStatus.ISSUED);
        invoice.setTotalAmount(postedSale.getGrandTotal());
        invoice.setDueDate(LocalDate.now().plusDays(postedSale.getCustomer().getPaymentTermsDays()));
        invoiceRepository.save(invoice);

        Customer customer = postedSale.getCustomer();
        BigDecimal newBalance = customer.getOutstandingBalance().add(invoice.getTotalAmount());
        customer.setOutstandingBalance(newBalance);
        customerRepository.save(customer);

        CustomerLedger ledgerEntry = new CustomerLedger();
        ledgerEntry.setCustomer(customer);
        ledgerEntry.setEntryType(LedgerEntryType.DEBIT);
        ledgerEntry.setAmount(invoice.getTotalAmount());
        ledgerEntry.setRunningBalance(newBalance);
        ledgerEntry.setReferenceType("INVOICE");
        ledgerEntry.setReferenceId(invoice.getId());
        ledgerEntry.setDescription("Invoice " + invoice.getInvoiceNumber());
        ledgerEntry.setCreatedBy(auditorAware.getCurrentAuditor().orElse(null));
        customerLedgerRepository.save(ledgerEntry);

        writeInvoicePostedOutboxEvent(invoice, customer);
        eventPublisher.publishEvent(
                new InvoicePostedEvent(invoice.getId(), invoice.getInvoiceNumber(), customer.getName(), invoice.getTotalAmount()));

        return postedSale;
    }

    // Written in the SAME transaction as the sale/invoice/ledger above - the outbox pattern's
    // whole point is that "the sale posted" and "an event exists to notify about it" can never
    // disagree, since both commit or roll back together. OutboxProcessingService (Phase 7)
    // picks this up asynchronously; this method never calls WhatsApp/email/PDF generation
    // directly, so this transaction's success never depends on an external provider responding.
    private void writeInvoicePostedOutboxEvent(Invoice invoice, Customer customer) {
        InvoicePostedEventPayload payload = new InvoicePostedEventPayload(
                invoice.getId(),
                invoice.getInvoiceNumber(),
                customer.getId(),
                customer.getName(),
                customer.getEmail(),
                customer.getWhatsappNumber(),
                invoice.getTotalAmount());
        try {
            OutboxEvent event = new OutboxEvent();
            event.setAggregateType("INVOICE");
            event.setAggregateId(invoice.getId());
            event.setEventType("INVOICE_POSTED");
            event.setPayload(objectMapper.writeValueAsString(payload));
            outboxEventRepository.save(event);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize outbox event payload for invoice " + invoice.getId(), e);
        }
    }
}
