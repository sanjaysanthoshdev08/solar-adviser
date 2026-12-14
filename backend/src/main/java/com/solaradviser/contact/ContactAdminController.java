package com.solaradviser.contact;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Admin page: read Contact page messages, mark them handled, delete them. ADMIN role only (see SecurityConfig). */
@RestController
@RequestMapping("/api/v1/admin/contact-messages")
public class ContactAdminController {

    public record HandledRequest(@NotNull Boolean handled) {}

    private final ContactService contactService;

    public ContactAdminController(ContactService contactService) {
        this.contactService = contactService;
    }

    /** status: open (default), handled or all. Newest first. */
    @GetMapping
    public List<ContactService.Message> list(@RequestParam(defaultValue = "open") String status) {
        return contactService.list(ContactService.Status.from(status));
    }

    @PatchMapping("/{id}")
    public ContactService.Message setHandled(@PathVariable long id, @Valid @RequestBody HandledRequest request) {
        return contactService.setHandled(id, request.handled());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        contactService.delete(id);
    }
}
