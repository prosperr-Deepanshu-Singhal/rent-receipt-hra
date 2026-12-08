package com.rentreceipt.logging;

import ch.qos.logback.classic.pattern.MessageConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import com.rentreceipt.core.Masking;

/**
 * Safety net: masks anything that looks like a PAN, phone number or UTR in every log message.
 * Code should still never log user details in the first place.
 */
public class MaskingMessageConverter extends MessageConverter {
    @Override
    public String convert(ILoggingEvent event) {
        return Masking.scrub(super.convert(event));
    }
}
