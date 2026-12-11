package in.choubeyshubham.booking_service.controller;


import in.choubeyshubham.booking_service.mapper.TicketMapper;
import in.choubeyshubham.booking_service.model.Ticket;
import in.choubeyshubham.booking_service.service.TicketService;
import in.choubeyshubham.payload.response.TicketResponse;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.common.errors.ResourceNotFoundException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @GetMapping("/{ticketNumber}")
    public ResponseEntity<TicketResponse> getTicketByNumber(
            @PathVariable String ticketNumber) throws ResourceNotFoundException {
        Ticket ticket = ticketService.getTicketByNumber(ticketNumber);
        return ResponseEntity.ok(TicketMapper.toResponse(ticket));
    }

    @GetMapping("/booking/{bookingId}")
    public ResponseEntity<List<TicketResponse>> getTicketsByBooking(
            @PathVariable Long bookingId) {
        List<Ticket> tickets = ticketService.getTicketsByBooking(bookingId);
        List<TicketResponse> responses = tickets.stream()
                .map(TicketMapper::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/passenger/{passengerId}")
    public ResponseEntity<List<TicketResponse>> getTicketsByPassenger(
            @PathVariable Long passengerId) {
        List<Ticket> tickets = ticketService.getTicketsByPassenger(passengerId);
        List<TicketResponse> responses = tickets.stream()
                .map(TicketMapper::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @PutMapping("/{ticketId}/cancel")
    public ResponseEntity<TicketResponse> cancelTicket(
            @PathVariable Long ticketId,
            @RequestHeader("X-User-Id") Long userId) throws ResourceNotFoundException {
        Ticket ticket = ticketService.cancelTicket(ticketId);
        return ResponseEntity.ok(TicketMapper.toResponse(ticket));
    }

    @PutMapping("/{ticketId}/use")
    public ResponseEntity<TicketResponse> markTicketAsUsed(
            @PathVariable Long ticketId,
            @RequestHeader("X-User-Id") Long userId) throws ResourceNotFoundException {
        Ticket ticket = ticketService.markTicketAsUsed(ticketId);
        return ResponseEntity.ok(TicketMapper.toResponse(ticket));
    }

    @PutMapping("/{ticketId}/refund")
    public ResponseEntity<TicketResponse> refundTicket(
            @PathVariable Long ticketId,
            @RequestHeader("X-User-Id") Long userId) throws ResourceNotFoundException {
        Ticket ticket = ticketService.refundTicket(ticketId);
        return ResponseEntity.ok(TicketMapper.toResponse(ticket));
    }
}
