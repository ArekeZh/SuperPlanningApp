package com.example.superplanningapp.account;

public record User(int id, String username, String email, String phone, String firstName,
                   String lastName, String birthday, String avatarPath) {
    public String displayName() {
        if (firstName == null || firstName.isBlank()) return username;
        return lastName == null || lastName.isBlank() ? firstName : firstName + " " + lastName;
    }
}
