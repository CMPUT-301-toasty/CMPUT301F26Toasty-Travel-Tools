package com.example.toastytraveltools.model

/**
 * A user's profile information and settings
 *
 * @property name the user's name
 * @property email the user's email
 * @property phone the user's phone number; "" when not given
 * @property deviceId use the device to identify the user
 * @property role the user's role, can be entrant(default), owner, admin
 * @property notificationsEnabled whether the user wants notifications, default is true
 * @property profileImageUrl download URL of the profile photo, "" when there is none
 *
 */

data class UserProfile (
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val deviceId: String = "",
    val role: String = "entrant", // entrant, owner, or admin
    val notificationsEnabled: Boolean = true,
    val profileImageUrl: String = ""
)