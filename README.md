# forpet — Pet Care & Directory App

**forpet** (`com.forpetcare.app`) is a Kotlin + Jetpack Compose Android app for discovering local pet care providers, booking verified appointments safely, managing pet health records, and finding nearby clinics, stores, groomers, boarders, and trainers across Hyderabad.

## Stack
- **Android**: Kotlin, Jetpack Compose Material 3 (`minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`)
- **Backend**: Node.js/Express (`server/`) hosted on Render Free (`https://forpet-api-gnxb.onrender.com`)
- **Firebase**: Auth, Cloud Firestore, Remote Config, FCM (`food-lens-623c7`, Spark plan)
- **Maps**: `osmdroid` + Photon geocoding + OSRM road routing + offline map downloads

---

## Curated Hyderabad Directory (37 Locations)

Source of truth: [`HyderabadDirectory.kt`](app/src/main/kotlin/com/forpet/app/data/fixtures/HyderabadDirectory.kt).  
Coordinates are approximate locality pins; tapping **Directions** in the app opens exact routing in Google Maps. These entries are informational only and cannot be booked through **forpet**.

### Kukatpally & Nearby — Vets & 24/7 Emergency (8)

| # | Name | Area | Category | Hours | Phone | Coordinates | Address |
|---|---|---|---|---|---|---|---|
| 1 | **Akshaya Pet Clinic** | Adithya Nagar, Kukatpally | 24/7 Emergency | Open 24 hours · Emergency, X-ray & surgery | +91 77997 46969 | `17.4985, 78.3992` | Flat 101, Srinivasa Nilayam, Plot 11C, Pragathi Nagar Rd, opp. SBI Bank, Adithya Nagar, Kukatpally 500072 |
| 2 | **Akshaya Pet Clinic (Pragathi Nagar)** | Pragathi Nagar | Vet Hospital | 10:00 AM – 9:00 PM · Diagnostics & grooming | +91 79977 45959 | `17.5378, 78.3932` | Ground Floor, Plot 990, near 3 Monkey Junction, Pragathi Nagar 500090 |
| 3 | **Akshaya Pet Clinic (Bachupally)** | Bachupally | Vet Hospital | 10:00 AM – 9:00 PM | +91 79977 46969 | `17.5329, 78.3629` | Shop G6, Prime Kasani, Nizampet Rd, beside Kowsalya Manidweepam, Bachupally 500090 |
| 4 | **Dr. D.VET Animal Hospital** | HMT Hills, Kukatpally | 24/7 Emergency | Open 24 hours · Emergency, surgery & grooming | — | `17.5032, 78.4041` | 369, Pragathi Nagar Rd, HMT Hills, Kukatpally 500072 |
| 5 | **Vetic Pet Clinic** | Bhagya Nagar Ph 3, Kukatpally | Vet Hospital | Consultations, lab tests & pet spa | +91 89290 43121 | `17.4865, 78.4090` | Madivada Homes, Ground Floor, Plot 190, Bhagya Nagar Phase 3, Kukatpally 500072 |
| 6 | **Vet Spot** | Vivekananda Nagar, Kukatpally | 24/7 Emergency | Open 24 hours | — | `17.4932, 78.4148` | Vivekananda Nagar, near Mana Hospital, Kukatpally 500072 |
| 7 | **Rishi's Pet Central & Clinic** | Nizampet | Vet Hospital | Clinic, vaccinations & pet feed | — | `17.5225, 78.3856` | Opposite Sangamithra School, Nizampet Road, Nizampet 500090 |
| 8 | **Fido Pet Clinic** | Aditya Nagar, Pragathi Nagar Rd | 24/7 Emergency | Open 24 hours | — | `17.5152, 78.3965` | Opposite HP Godown, Pragathi Nagar Road, Aditya Nagar 500090 |

### Kukatpally & Nearby — Stores, Grooming, Boarding & Training (8)

| # | Name | Area | Category | Hours / Services | Coordinates | Address |
|---|---|---|---|---|---|---|
| 9 | **Scoopy Scrub** | KPHB Colony, Phase 3 | Grooming & Boarding | Pet grooming, spa & accessories | `17.4848, 78.3886` | LIG 16/2, 3rd Phase, KPHB Colony (below Mi Service Centre), Hyderabad |
| 10 | **Nikkis Pet World & Clinic** | Kukatpally / KPHB | Pet Store | Pet supplies, clinic & grooming spa | `17.4892, 78.3924` | KPHB & Miyapur main road service zone, Hyderabad |
| 11 | **Paws and Co Pet Store** | Allwin Colony, Kukatpally | Pet Store | Food, treats & accessories | `17.5015, 78.4192` | Allwin Colony Main Road, beside Balaji Dabba, Kukatpally |
| 12 | **Pretty Paw Pet Grooming Studio** | KPHB Colony, Phase 4 | Grooming & Boarding | Pet styling & boarding | `17.4806, 78.3812` | 4th Phase Road, near RTO Office, KPHB, Kukatpally |
| 13 | **HV Petvilla** | Nizampet / Bachupally | Grooming & Boarding | Dog, cat & small pet boarding | `17.5268, 78.3742` | Nizampet residential zone (serves Pragathi Nagar, Bachupally & Miyapur) |
| 14 | **Danny Pets Store & Kennels** | Miyapur | Pet Store | Pet food, supplies & grooming guidance | `17.4982, 78.3568` | H.No 1-276, Balaji Nagar, beside Angara Restaurant, near Miyapur X Roads |
| 15 | **Pet Boarding Point** | Moosapet | Grooming & Boarding | Short & long-term pet boarding | `17.4685, 78.4207` | Flat 302, H.No 12-7, Kukatpally Y Junction, Moosapet |
| 16 | **K9 Behave Dog Training** | Allwyn Colony / KPHB | Park & Training | Obedience & puppy socialization | `17.4962, 78.3845` | Allwyn Colony & KPHB Colony service area, Kukatpally |

### Central & West Hyderabad — Vets & 24/7 Emergency (9)

| # | Name | Area | Category | Hours | Phone | Coordinates | Address |
|---|---|---|---|---|---|---|---|
| 17 | **MaxPetZ Jubilee Hills** | Jubilee Hills | 24/7 Emergency | Open 24 hours · Multi-specialty ICU & surgery | — | `17.4295, 78.4148` | Anshu Colors Building, Road No. 1, Park View Enclave, Jubilee Hills 500034 |
| 18 | **Seven Oaks Pet Hospital** | Jubilee Hills | 24/7 Emergency | Open 24 hours · Hospital, boarding & spa | +91 83677 00772 | `17.4342, 78.3995` | 770H, Road No. 44, CBI Colony, Jubilee Hills 500033 |
| 19 | **Crown Vet** | Banjara Hills | 24/7 Emergency | Open 24 hours · Surgical suite & lab | +91 88506 04503 | `17.4162, 78.4425` | Ground Floor, Road No. 10, Banjara Hills, Hyderabad |
| 20 | **The Animal Care Clinic** | Banjara Hills | Vet Hospital | Wellness, exotic pets & travel certs | — | `17.4228, 78.4462` | Door No. 8-2-414, Road No. 4, opp. Mount Kailash Apts, Banjara Hills 500034 |
| 21 | **Mr. Vet Animal Hospital** | Gachibowli | 24/7 Emergency | Open 24 hours · Emergency & diagnostics | +91 96767 55544 | `17.4488, 78.3532` | HIG 4-92, DLF Rd, behind GHMC Dog Park, Jayabheri Enclave, Gachibowli 500032 |
| 22 | **Bhairava Pet Hospital** | Nanakramguda, Gachibowli | Vet Hospital | Emergency response & diagnostics | — | `17.4230, 78.3422` | Beside Santosh Dhaba, Nanakramguda, Gachibowli 500032 |
| 23 | **Vetcare Pet Hospital** | Shaikpet | Vet Hospital | Extended care & treatment plans | — | `17.4066, 78.3942` | Opposite Kanaka Durga Temple, OU Colony, Shaikpet 500008 |
| 24 | **Pet Park Clinic** | Begumpet | Vet Hospital | General consultations & local care | +91 99634 85054 | `17.4462, 78.4630` | H.No 1-10-52/ABC, Chikoti Gardens, Begumpet 500016 |
| 25 | **Vetic Pet Clinic (Kapra)** | Kapra, Secunderabad | Vet Hospital | Diagnostics & preventive care | +91 89290 43121 | `17.4842, 78.5562` | Plot 52, Hi-Tension Rd, Manju Enclave, Kapra, Secunderabad |

### Central & West Hyderabad — Stores, Grooming, Boarding & Parks (12)

| # | Name | Area | Category | Hours / Services | Coordinates | Address |
|---|---|---|---|---|---|---|
| 26 | **Heads Up For Tails (Banjara Hills)** | Banjara Hills | Pet Store | Pet store & grooming spa | `17.4126, 78.4362` | 8-2-681 / BA / B1, Road No. 12, Banjara Hills, Hyderabad |
| 27 | **Heads Up For Tails (Madhapur)** | Kavuri Hills, Madhapur | Pet Store | Pet food, toys & spa | `17.4398, 78.3910` | Raghuma Towers, Hitech City Rd, Kavuri Hills, Madhapur |
| 28 | **Heads Up For Tails (Sarath City Mall)** | Kondapur | Pet Store | Store & grooming spa inside mall | `17.4582, 78.3638` | Shop 120, UGF, Sarath City Capital Mall, Whitefields, Kondapur 500084 |
| 29 | **Ammu's Pets & Kennels** | Banjara Hills | Pet Store | Food, treats, cages & accessories | `17.4258, 78.4502` | LGF, Alpha Business Centre, Nagarjuna Circle, Road No. 1, Banjara Hills |
| 30 | **Zigly Pet Care** | Jubilee Hills | Pet Store | Retail, spa & vet consultations | `17.4316, 78.4090` | Jubilee Hills commercial zone, Hyderabad |
| 31 | **Doggy Ville (The Canine Club)** | Gachibowli | Grooming & Boarding | Cage-free boarding, daycare, pool & spa | `17.4368, 78.3490` | Beside Masjid E Mohammedia, Phase 1, TNGOS Colony, Gachibowli 500046 |
| 32 | **Just Groom Luxury Pet Salon** | Banjara Hills | Grooming & Boarding | Breed haircuts & medicated baths | `17.4108, 78.4318` | 564/A42, near Federal Bank, Road No. 12, MLA Colony, Banjara Hills 500096 |
| 33 | **Little's Pet Paradise** | Banjara Hills | Grooming & Boarding | Grooming & small-scale boarding | `17.4184, 78.4408` | Road No. 11, Banjara Hills 500034 |
| 34 | **GHMC Dog Park** | Gachibowli | Park & Training | Public off-leash park & agility zone | `17.4496, 78.3548` | HIG-A-78, DLF Rd, Jayabheri Enclave, Gachibowli 500032 |
| 35 | **Canine Pet Care & Grooming Saloon** | Jubilee Hills | Park & Training | Dog training & grooming | `17.4328, 78.4048` | Opposite Urban Mingle, Road No. 36, Jubilee Hills 500033 |
| 36 | **Paws Whisperer** | Jubilee Hills | Park & Training | Professional training & pet care | `17.4310, 78.4026` | Near Tonique, Road No. 36, Jubilee Hills 500033 |
| 37 | **Yes Paws** | Kondapur | Park & Training | Training consultations & pet supplies | `17.4655, 78.3596` | Opposite Just Bake, Botanical Garden Rd, Kondapur 500084 |

---

## Development & Checks

```powershell
# Android unit tests & debug APK
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon

# Express backend tests
npm --prefix server test

# Firestore security rules tests (requires Java 21 + firebase-tools@14)
npx -y firebase-tools@14.4.0 emulators:exec --only firestore "npm --prefix tests/rules test"
```

See [`PRODUCTION_REVIEW.md`](PRODUCTION_REVIEW.md) for the historical engineering audit.
