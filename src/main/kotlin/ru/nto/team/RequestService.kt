package ru.nto.team
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit
@Service
class RequestService(private val requests: PassRequestRepository, private val staff: StaffService, private val clock: Clock) {
    fun list(code: String, status: String?): List<RequestListDto> {
        val host = staff.resolve(code)
        val filter = status?.let { value ->
            RequestStatus.entries.find { it.name == value } ?: throw ApiException(400, "Invalid status")
        }
        return requests.findByHostIdOrderByValidFromAscIdAsc(host.id)
            .filter { filter == null || it.status == filter }
            .map { RequestListDto(it.id, it.fullName, it.validFrom, it.validTo, it.status) }
    }
    private fun find(id: Long) = requests.findById(id).orElseThrow { ApiException(404, "Request not found") }
    private fun own(code: String, id: Long): PassRequest {
        val host = staff.resolve(code)
        return find(id).also { if (it.host.id != host.id) throw ApiException(404, "Request not found") }
    }
    fun details(code: String, id: Long) = own(code, id).details()
    @Transactional
    fun create(code: String, body: CreateRequestBody): RequestDetailsDto {
        val host = staff.resolve(code)
        val now = LocalDateTime.now(clock)
        val errors = linkedMapOf<String, String>()
        fun text(value: String?, field: String, min: Int, max: Int): String {
            val result = value?.trim().orEmpty()
            if (result.length !in min..max) errors[field] = "Invalid length"
            return result
        }
        val name = text(body.fullName, "fullName", 5, 150)
        val phone = body.phone?.trim().orEmpty()
        if (!Regex("\\+7[0-9]{10}").matches(phone)) errors["phone"] = "Invalid phone"
        val organization = body.organization?.trim()?.takeIf { it.isNotEmpty() }
        if (organization != null && organization.length > 150) errors["organization"] = "Too long"
        val purpose = text(body.purpose, "purpose", 5, 200)
        fun date(value: String?, field: String): LocalDateTime? {
            val input = value?.trim().orEmpty()
            return try {
                require(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}").matches(input))
                LocalDateTime.parse(input, DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss").withResolverStyle(ResolverStyle.STRICT))
            } catch (_: IllegalArgumentException) {
                errors[field] = "Invalid date"; null
            } catch (_: java.time.format.DateTimeParseException) {
                errors[field] = "Invalid date"; null
            }
        }
        val from = date(body.validFrom, "validFrom")
        val to = date(body.validTo, "validTo")
        if (from != null && from < now) errors["validFrom"] = "Must not be in past"
        if (from != null && to != null && (to <= from || to.toLocalDate() != from.toLocalDate())) errors["validTo"] = "Invalid interval"
        if (errors.isNotEmpty()) throw FieldErrors(errors)
        val start = requireNotNull(from)
        val end = requireNotNull(to)
        if (requests.findByHostIdOrderByValidFromAscIdAsc(host.id).any {
            it.phone == phone && it.status in listOf(RequestStatus.PENDING, RequestStatus.APPROVED) && start < it.validTo && it.validFrom < end
        }) throw ApiException(409, "Duplicate request")
        val stamp = now.truncatedTo(ChronoUnit.SECONDS)
        return requests.save(PassRequest(host=host, fullName=name, phone=phone, organization=organization, purpose=purpose, validFrom=start, validTo=end, status=RequestStatus.PENDING, comment=null, createdAt=stamp, updatedAt=stamp)).details()
    }
    private fun transition(request: PassRequest, status: RequestStatus, comment: String?): RequestDetailsDto {
        if (request.status != RequestStatus.PENDING) throw ApiException(409, "Invalid status transition")
        request.status = status
        request.comment = comment
        request.updatedAt = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS)
        return requests.save(request).details()
    }
    @Transactional
    fun cancel(code: String, id: Long) = transition(own(code, id), RequestStatus.CANCELLED, null)
    @Transactional
    fun decide(id: Long, body: DecisionBody): RequestDetailsDto {
        val request = find(id)
        val errors = linkedMapOf<String, String>()
        val target = body.status?.trim()
        if (target !in listOf("APPROVED", "REJECTED")) errors["status"] = "Invalid status"
        val comment = body.comment?.trim()
        if (target == "REJECTED" && (comment == null || comment.length !in 1..500)) errors["comment"] = "Invalid comment"
        if (errors.isNotEmpty()) throw FieldErrors(errors)
        return transition(request, RequestStatus.valueOf(target!!), if (target == "REJECTED") comment else null)
    }
}

