package com.rentreceipt.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Transparently encrypts a String column into BYTEA. */
@Converter
public class EncryptedStringConverter implements AttributeConverter<String, byte[]> {

    @Override
    public byte[] convertToDatabaseColumn(String attribute) {
        return attribute == null ? null : FieldEncryptor.get().encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(byte[] dbData) {
        return dbData == null ? null : FieldEncryptor.get().decrypt(dbData);
    }
}
