workspace "ClubPass" "Tickets for student club events: browse, book, pay, and check in." {

    model {
        visitor = person "Visitor" "Browses events, books tickets, pays, and cancels bookings"
        organizer = person "Organizer" "Publishes club events and checks in tickets at the entrance"

        clubPass = softwareSystem "ClubPass" "Ticket booking, payment tracking, and check-in system for student clubs" {
            webApp = container "Web App" "User interface for visitors and organizers" "HTML, JavaScript" "Browser"
            api = container "API" "Enforces business rules, ticket lifecycle, and exposes REST endpoints" "Java"
            database = container "Database" "Stores events, tickets, visitors, organizers, clubs, and outbox tasks" "SQLite" "Database"
        }

        paymentProvider = softwareSystem "Payment Provider" "Processes online ticket payments and refunds" "External"

        visitor -> webApp "Browses events, books and manages tickets using"
        organizer -> webApp "Publishes events and scans tickets using"
        webApp -> api "Calls" "JSON/HTTP"
        api -> database "Reads and writes" "SQL"
        api -> paymentProvider "Creates payment sessions and processes refunds via" "HTTPS"
    }

    views {
        systemContext clubPass "context" {
            include *
            autolayout tb
        }

        container clubPass "containers" {
            include *
            autolayout tb
        }

        styles {
            element "Person" {
                shape Person
                background #08427b
                color #ffffff
            }
            element "Software System" {
                background #1168bd
                color #ffffff
            }
            element "External" {
                background #999999
                color #ffffff
            }
            element "Container" {
                background #438dd5
                color #ffffff
            }
            element "Browser" {
                shape WebBrowser
            }
            element "Database" {
                shape Cylinder
            }
        }
    }
}