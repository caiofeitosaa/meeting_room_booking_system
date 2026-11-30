package meeting_room_booking_system.controller;

import meeting_room_booking_system.dtos.meeting_room_dtos.DeleteMeetingRoomRequest;
import meeting_room_booking_system.dtos.meeting_room_dtos.MeetingRoomRequest;
import meeting_room_booking_system.dtos.meeting_room_dtos.MeetingRoomResponse;
import meeting_room_booking_system.dtos.meeting_room_dtos.SearchByRoomNumberRequest;
import meeting_room_booking_system.service.MeetingRoomService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.time.LocalDateTime;

@RestController
@RequestMapping ("/rooms")
public class MeetingRoomController {
    private final MeetingRoomService meetingRoomService;

    public MeetingRoomController (MeetingRoomService meetingRoomService) {
        this.meetingRoomService = meetingRoomService;
    } // end of constructor for dependency injection

    @PostMapping ("/create")
    public void createMeetingRoom (@Valid @RequestBody MeetingRoomRequest request) {
        meetingRoomService.createMeetingRoom(request);
    } // end of create meeting room method

    @DeleteMapping ("/delete")
    public void deleteMeetingRoom (@Valid @RequestBody DeleteMeetingRoomRequest request) {
        meetingRoomService.deleteMeetingRoom(request);
    } // end of delete meeting room method

    @GetMapping
    public java.util.List<MeetingRoomResponse> listMeetingRooms () {
        return meetingRoomService.listMeetingRooms();
    } // end of list rooms method

    @GetMapping ("/available")
    public java.util.List<MeetingRoomResponse> listAvailableMeetingRooms (@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDateTime, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDateTime) {
        return meetingRoomService.listAvailableMeetingRooms(startDateTime, endDateTime);
    } // end of list available rooms method

    @GetMapping (value = "/search", params = "roomNumber")
    public MeetingRoomResponse searchByRoomNumberParameter (@RequestParam Integer roomNumber) {
        return meetingRoomService.searchMeetingRoomByRoomNumber(new SearchByRoomNumberRequest(roomNumber));
    } // end of search by room number method
} // end of class body
