
package com.hello.dto;

public class UserSearchResponse {

    private Long id;
    private String name;
    private String phoneNumber;
    private String profilePicture;

    public UserSearchResponse(Long id, String name,
            String phoneNumber, String profilePicture) {
        this.id = id;
        this.name = name;
        this.phoneNumber = phoneNumber;
        this.profilePicture = profilePicture;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getProfilePicture() {
        return profilePicture;
    }
}
