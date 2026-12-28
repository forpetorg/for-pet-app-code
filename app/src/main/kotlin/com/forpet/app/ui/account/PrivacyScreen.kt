package com.forpet.app.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.forpet.app.ui.components.ForpetCard
import com.forpet.app.ui.components.ForpetTopBar

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val sections = listOf(
        "Terms of use" to
            "By using forpet you agree to give true details, to use the app for real pet care bookings, and to treat other users with respect. You must not post false listings, fake reviews, or harmful content. forpet can remove content and accounts that break these terms. A confirmed booking is an agreement between the pet owner and the provider; forpet helps them connect and does not provide the pet care itself.",
        "What's public" to
            "Your business name, area, description, service type, services, rupee prices, and open times appear on your provider listing so guests and owners can browse.",
        "What stays private" to
            "Your email address, personal profile, and pets are private. Only the provider you send a booking request to receives the pet details attached to that request.",
        "Sharing phone numbers" to
            "Your phone number is never stored on waiting requests and is only revealed to a provider after they confirm your booking. Declined or cancelled requests never expose your number.",
        "One account, two roles" to
            "Only the pet owner can cancel a waiting request. Only the provider can confirm, decline, or mark a confirmed booking as completed. Confirming one request locks that slot and declines other waiting requests automatically.",
        "Deleting your account" to
            "Deleting your account permanently removes your profile, pets, saved providers, listing, services, open times, and Firebase Auth account. Waiting bookings are cancelled or declined, and past booking records are anonymized (name replaced and phone cleared) so the other participant keeps non-identifying history.",
        "Hyderabad & Kukatpally map directory" to
            "The Nearby Vets & Pet Stores map is an informational directory powered by OpenStreetMap and Google Maps directions. Those clinics and stores are not booked through forpet.",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ForpetTopBar(title = "Privacy & safety", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(sections) { (heading, body) ->
                ForpetCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
