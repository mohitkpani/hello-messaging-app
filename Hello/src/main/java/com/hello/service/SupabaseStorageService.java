
package com.hello.service;

import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.client.RestClient;

@Service
public class SupabaseStorageService {

    private final RestClient restClient;

    @Value("${supabase.url}")
    private String supabaseUrl;

    @Value("${supabase.secret-key}")
    private String secretKey;

    @Value("${supabase.bucket}")
    private String bucketName;

    public SupabaseStorageService() {
        this.restClient = RestClient.create();
    }

    // Upload message attachment
    public String uploadFile(MultipartFile file, Long messageId)
            throws Exception {

        String storagePath = "messages/"
                + messageId + "/"
                + UUID.randomUUID();

        uploadToSupabase(file, storagePath);

        return storagePath;
    }

    // Upload profile picture
    public String uploadProfilePicture(
            MultipartFile file, Long userId) throws Exception {

        String storagePath = "profiles/"
                + userId + "/"
                + UUID.randomUUID();

        uploadToSupabase(file, storagePath);

        return storagePath;
    }

    // Common Supabase upload method
    private void uploadToSupabase(
            MultipartFile file, String storagePath) throws Exception {

        String contentType = file.getContentType();

        if (contentType == null || contentType.isBlank()) {
            throw new IllegalArgumentException(
                    "File content type is required");
        }

        String uploadUrl = supabaseUrl
                + "/storage/v1/object/"
                + bucketName + "/"
                + storagePath;

        restClient.put()
                .uri(uploadUrl)
                .header("Authorization", "Bearer " + secretKey)
                .header("apikey", secretKey)
                .contentType(MediaType.parseMediaType(contentType))
                .body(file.getBytes())
                .retrieve()
                .toBodilessEntity();
    }

    // Generate temporary signed URL
    public String createSignedUrl(String storagePath) {

        Map<String, Object> requestBody = Map.of(
                "expiresIn", 300
        );

        Map<?, ?> response = restClient.post()
                .uri(supabaseUrl + "/storage/v1/object/sign/"
                        + bucketName + "/" + storagePath)
                .header("Authorization", "Bearer " + secretKey)
                .header("apikey", secretKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(Map.class);

        if (response == null || response.get("signedURL") == null) {
            throw new IllegalStateException(
                    "Supabase did not return a signed URL");
        }

        String signedPath = response.get("signedURL").toString();

        if (signedPath.startsWith("http")) {
            return signedPath;
        }

        return supabaseUrl + "/storage/v1" + signedPath;
    }
    

public String uploadProfilePicture(
        MultipartFile file,
        String phoneNumber) throws Exception {

    String extension = "jpg";

    String contentType = file.getContentType();

    if ("image/png".equals(contentType)) {
        extension = "png";
    } else if ("image/webp".equals(contentType)) {
        extension = "webp";
    }

    String storagePath = "profiles/"
            + phoneNumber + "/"
            + UUID.randomUUID() + "." + extension;

    String uploadUrl = supabaseUrl
            + "/storage/v1/object/"
            + bucketName + "/"
            + storagePath;

    restClient.put()
            .uri(uploadUrl)
            .header("Authorization", "Bearer " + secretKey)
            .header("apikey", secretKey)
            .contentType(MediaType.parseMediaType(contentType))
            .body(file.getBytes())
            .retrieve()
            .toBodilessEntity();

    return storagePath;
}

public void deleteFile(String storagePath) {

    restClient.delete()
            .uri(supabaseUrl + "/storage/v1/object/"
                    + bucketName + "/" + storagePath)
            .header("Authorization", "Bearer " + secretKey)
            .header("apikey", secretKey)
            .retrieve()
            .toBodilessEntity();
}

}
