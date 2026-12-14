package com.solaradviser.contact;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/** The Contact page form. Open to everyone; if the sender is signed in the message is linked to their account. */
@RestController
@RequestMapping("/api/v1/contact")
public class ContactController {

    private final ContactService contactService;

    public ContactController(ContactService contactService) {
        this.contactService = contactService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ContactService.Saved send(@Valid @RequestBody ContactRequest request,
                                     @AuthenticationPrincipal Jwt jwt,
                                     HttpServletRequest http) {
        Long userId = jwt == null ? null : Long.valueOf(jwt.getSubject());
        return contactService.save(request, userId, http.getRemoteAddr());
    }
}
