package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.model.CustomerLedger;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.enums.CustomerStatus;
import com.shahbazcom.sales.domain.repository.CustomerLedgerRepository;
import com.shahbazcom.sales.domain.repository.CustomerRepository;
import com.shahbazcom.sales.domain.repository.CustomerRepositoryCustom;
import com.shahbazcom.sales.domain.repository.CustomerSearchCriteria;
import com.shahbazcom.sales.domain.repository.UserRepository;
import com.shahbazcom.sales.domain.service.CustomerCodeGenerator;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerApplicationService {

    private final CustomerRepository customerRepository;
    private final CustomerRepositoryCustom customerSearchRepository;
    private final UserRepository userRepository;
    private final CustomerCodeGenerator customerCodeGenerator;
    private final CustomerLedgerRepository customerLedgerRepository;

    public CustomerApplicationService(
            CustomerRepository customerRepository,
            CustomerRepositoryCustom customerSearchRepository,
            UserRepository userRepository,
            CustomerCodeGenerator customerCodeGenerator,
            CustomerLedgerRepository customerLedgerRepository) {
        this.customerRepository = customerRepository;
        this.customerSearchRepository = customerSearchRepository;
        this.userRepository = userRepository;
        this.customerCodeGenerator = customerCodeGenerator;
        this.customerLedgerRepository = customerLedgerRepository;
    }

    @Transactional
    public Customer create(CreateCustomerCommand command) {
        Customer customer = new Customer();
        customer.setCustomerCode(customerCodeGenerator.nextCustomerCode());
        customer.setName(command.name());
        customer.setContactPerson(command.contactPerson());
        customer.setMobile(command.mobile());
        customer.setWhatsappNumber(command.whatsappNumber());
        customer.setEmail(command.email());
        customer.setTaxRegistrationNo(command.taxRegistrationNo());
        BigDecimal opening = command.openingBalance() == null ? BigDecimal.ZERO : command.openingBalance();
        customer.setOpeningBalance(opening);
        customer.setOutstandingBalance(opening);
        customer.setCreditLimit(command.creditLimit() == null ? BigDecimal.ZERO : command.creditLimit());
        customer.setPaymentTermsDays(command.paymentTermsDays());
        customer.setAssignedSalesman(resolveSalesman(command.assignedSalesmanId()));
        return customerRepository.save(customer);
    }

    @Transactional
    public Customer update(UUID id, UpdateCustomerCommand command) {
        Customer customer = getById(id);
        customer.setName(command.name());
        customer.setContactPerson(command.contactPerson());
        customer.setMobile(command.mobile());
        customer.setWhatsappNumber(command.whatsappNumber());
        customer.setEmail(command.email());
        customer.setTaxRegistrationNo(command.taxRegistrationNo());
        customer.setCreditLimit(command.creditLimit() == null ? BigDecimal.ZERO : command.creditLimit());
        customer.setPaymentTermsDays(command.paymentTermsDays());
        customer.setAssignedSalesman(resolveSalesman(command.assignedSalesmanId()));
        return customerRepository.save(customer);
    }

    public Customer getById(UUID id) {
        return customerRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("customer", id));
    }

    public Page<Customer> list(String search, Boolean hasOutstandingBalance, Pageable pageable) {
        if ((search == null || search.isBlank()) && hasOutstandingBalance == null) {
            return customerRepository.findAll(pageable);
        }
        return customerSearchRepository.search(new CustomerSearchCriteria(search, hasOutstandingBalance), pageable);
    }

    @Transactional
    public Customer deactivate(UUID id) {
        Customer customer = getById(id);
        customer.setStatus(CustomerStatus.DEACTIVATED);
        return customerRepository.save(customer);
    }

    @Transactional
    public Customer activate(UUID id) {
        Customer customer = getById(id);
        customer.setStatus(CustomerStatus.ACTIVE);
        return customerRepository.save(customer);
    }

    public Page<CustomerLedger> getLedger(UUID customerId, Pageable pageable) {
        return customerLedgerRepository.findAllByCustomerIdOrderByEntryDateDesc(customerId, pageable);
    }

    private User resolveSalesman(UUID salesmanId) {
        if (salesmanId == null) {
            return null;
        }
        return userRepository
                .findById(salesmanId)
                .orElseThrow(() -> new ResourceNotFoundException("user", salesmanId));
    }
}
