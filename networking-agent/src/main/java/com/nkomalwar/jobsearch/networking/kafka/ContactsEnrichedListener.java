package com.nkomalwar.jobsearch.networking.kafka;

import com.nkomalwar.jobsearch.common.event.ContactsEnrichedEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.networking.service.NetworkingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code contacts.enriched} and asks the {@link NetworkingService} to draft outreach
 * for the suggested leads. The networking agent sits one hop downstream of the recruiter agent:
 * {@code jobs.analyzed → contacts.enriched → outreach.drafted}.
 */
@Component
public class ContactsEnrichedListener {

    private static final Logger log = LoggerFactory.getLogger(ContactsEnrichedListener.class);

    private final NetworkingService networkingService;

    public ContactsEnrichedListener(NetworkingService networkingService) {
        this.networkingService = networkingService;
    }

    @KafkaListener(topics = Topics.CONTACTS_ENRICHED, groupId = "networking-agent")
    public void onContactsEnriched(ContactsEnrichedEvent event) {
        log.info("[networking] received contacts.enriched jobKey={} ({} leads)",
                event.jobKey(), event.contacts() == null ? 0 : event.contacts().size());
        try {
            networkingService.draftOutreach(event.job(), event.contacts());
        } catch (Exception e) {
            log.error("[networking] failed to draft outreach jobKey={}: {}",
                    event.jobKey(), e.getMessage(), e);
        }
    }
}
