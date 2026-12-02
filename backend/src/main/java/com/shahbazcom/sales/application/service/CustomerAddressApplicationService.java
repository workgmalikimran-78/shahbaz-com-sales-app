package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.model.CustomerAddress;
import com.shahbazcom.sales.domain.repository.CustomerAddressRepository;
import com.shahbazcom.sales.domain.repository.CustomerRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerAddressApplicationService {

    private final CustomerAddressRepository customerAddressRepository;
    private final CustomerRepository customerRepository;

    public CustomerAddressApplicationService(
            CustomerAddressRepository customerAddressRepository, CustomerRepository customerRepository) {
        this.customerAddressRepository = customerAddressRepository;
        this.customerRepository = customerRepository;
    }

    @Transactional
    public CustomerAddress addAddress(UUID customerId, CreateCustomerAddressCommand command) {
        Customer customer = customerRepository
                .findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("customer", customerId));

        CustomerAddress address = new CustomerAddress();
        address.setCustomer(customer);
        address.setAddressType(command.addressType() == null ? "BUSINESS" : command.addressType());
        address.setLine1(command.line1());
        address.setLine2(command.line2());
        address.setCity(command.city());
        address.setState(command.state());
        address.setPostalCode(command.postalCode());
        address.setCountry(command.country());
        address.setDefaultAddress(command.defaultAddress());
        return customerAddressRepository.save(address);
    }

    public List<CustomerAddress> listAddresses(UUID customerId) {
        return customerAddressRepository.findAllByCustomerId(customerId);
    }

    @Transactional
    public void deleteAddress(UUID customerId, UUID addressId) {
        CustomerAddress address = customerAddressRepository
                .findById(addressId)
                .filter(a -> a.getCustomer().getId().equals(customerId))
                .orElseThrow(() -> new ResourceNotFoundException("customer address", addressId));
        customerAddressRepository.delete(address);
    }
}
