package ru.nto.team
import jakarta.persistence.*
@Entity @Table(name="staff")
class Staff(
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) var id: Long = 0,
    var code: String = "",
    var fullName: String = "",
)
