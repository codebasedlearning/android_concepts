// (C) A.Voß, a.voss@fh-aachen.de, info@codebasedlearning.dev

package de.fh_aachen.android.adaptive_layouts

// The data of the inbox: invented messages.
data class Message(val id: Int, val from: String, val subject: String, val body: String)

val messages = listOf(
    Message(1, "Mila", "Lab tomorrow", "Don't forget: tomorrow's lab starts at 9, not at 10. Bring your laptop with Android Studio already updated - the wifi in room 2 is slow."),
    Message(2, "Jonas", "Rotation bug", "Found it! The state was in a plain remember, so it was gone after every rotation. rememberSaveable fixed it."),
    Message(3, "Course team", "Exam dates", "The exam dates are fixed now. Two slots, both in February. Registration opens next week."),
    Message(4, "Lea", "Shared elements", "Have you seen the card flying into the detail screen? Turn on slow motion, it is beautiful."),
    Message(5, "Tim", "Emulator camera", "The webcam works now - macOS had simply never asked for the camera permission. Terminal start did the trick."),
    Message(6, "Sara", "Room migration", "I renamed my database class and the AutoMigration broke. The schema folder is named after the class. Moved it, all fine."),
    Message(7, "Ben", "Coffee?", "Coffee at 3 in the cafeteria? I need a break from Gradle sync."),
    Message(8, "Nora", "Adaptive layout", "On the tablet emulator the bottom bar turns into a rail. On my desktop window it even became a drawer."),
    Message(9, "Course team", "Project groups", "Please register your project groups by Friday. Three to four people per group."),
    Message(10, "Paul", "Supabase RLS", "My cars table returned an empty list. Of course: RLS on, no policy for authenticated. One line of SQL."),
    Message(11, "Emma", "Dark mode", "Light text on a light yellow card in dark mode - I finally understand why color roles come in pairs."),
    Message(12, "Finn", "Weekend", "Anyone up for a hike on Saturday? No laptops allowed."),
)

fun messageById(id: Int): Message = messages.first { it.id == id }
