package com.example.paytrack.invoice;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import jakarta.annotation.PreDestroy;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;

@Service
public class PdfStorageService {

    private final String storageType;
    private final String bucket;
    private final S3Client s3Client;

    public PdfStorageService(
            @Value("${paytrack.pdf.storage-type:local}")
            String storageType,

            @Value("${paytrack.s3.endpoint:}")
            String endpoint,

            @Value("${paytrack.s3.bucket:paytrack-pdfs}")
            String bucket,

            @Value("${paytrack.s3.region:us-east-1}")
            String region) {

        this.storageType = storageType;
        this.bucket = bucket;

        if ("s3".equalsIgnoreCase(storageType)) {

            S3ClientBuilder builder = S3Client.builder()
                    .region(Region.of(region));

            if (endpoint != null && !endpoint.isBlank()) {

                builder.endpointOverride(URI.create(endpoint))
                        .forcePathStyle(true);
            }

            this.s3Client = builder.build();

        } else if ("local".equalsIgnoreCase(storageType)) {

            this.s3Client = null;

        } else {

            throw new IllegalArgumentException(
                    "Unsupported PDF storage type: "
                            + storageType);
        }
    }

    public void store(
            String storageDirectory,
            String fileName,
            byte[] pdfBytes) throws IOException {

        validateFileName(fileName);

        if ("s3".equalsIgnoreCase(storageType)) {

            PutObjectRequest request =
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(fileName)
                            .contentType("application/pdf")
                            .build();

            s3Client.putObject(
                    request,
                    RequestBody.fromBytes(pdfBytes));

        } else {

            Path directory = Path.of(storageDirectory)
                    .toAbsolutePath()
                    .normalize();

            Files.createDirectories(directory);

            Path filePath = directory.resolve(fileName)
                    .normalize();

            if (!filePath.startsWith(directory)) {

                throw new SecurityException(
                        "Invalid PDF storage path");
            }

            Files.write(filePath, pdfBytes);
        }
    }

    public byte[] retrieve(
            String storageDirectory,
            String fileName) throws IOException {

        validateFileName(fileName);

        if ("s3".equalsIgnoreCase(storageType)) {

            try {

                GetObjectRequest request =
                        GetObjectRequest.builder()
                                .bucket(bucket)
                                .key(fileName)
                                .build();

                return s3Client.getObjectAsBytes(request)
                        .asByteArray();

            } catch (NoSuchKeyException exception) {

                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "PDF not found");
            }

        } else {

            Path directory = Path.of(storageDirectory)
                    .toAbsolutePath()
                    .normalize();

            Path filePath = directory.resolve(fileName)
                    .normalize();

            if (!filePath.startsWith(directory)) {

                throw new SecurityException(
                        "Invalid PDF storage path");
            }

            if (!Files.isRegularFile(filePath)) {

                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "PDF not found");
            }

            return Files.readAllBytes(filePath);
        }
    }

    private void validateFileName(String fileName) {

        if (fileName == null ||
                !fileName.matches("[A-Za-z0-9_-]+\\.pdf")) {

            throw new SecurityException(
                    "Invalid PDF file name");
        }
    }

    @PreDestroy
    public void close() {

        if (s3Client != null) {

            s3Client.close();
        }
    }
}