package ru.nto.team

import java.time.LocalDateTime
import jakarta.persistence.*

// TODO: JPA entity for pass_request, including a staff association and generated Long ID.
// No @Entity yet: the unfinished model must not prevent application startup.
@Entity @Table(name="pass_request")
class PassRequest(
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) var id: Long = 0,
    @ManyToOne(fetch=FetchType.EAGER) @JoinColumn(name="host_id") var host: Staff,
    var fullName: String,
    var phone: String,
    var organization: String?,
    var purpose: String,
    var validFrom: LocalDateTime,
    var validTo: LocalDateTime,
    @Enumerated(EnumType.STRING) var status: RequestStatus,
    var comment: String?,
    var createdAt: LocalDateTime,
    var updatedAt: LocalDateTime,
)

