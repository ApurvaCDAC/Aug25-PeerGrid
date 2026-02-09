package com.peergrid.backend.controller;

// COMMAND: Import DTO class for handling video signal requests from frontend
import com.peergrid.backend.dto.SignalRequest;
// COMMAND: Import User entity class that represents users in the system
import com.peergrid.backend.entity.User;
// COMMAND: Import repository interface for database operations on User entity
import com.peergrid.backend.repository.UserRepository;
// COMMAND: Import Spring's dependency injection annotation
import org.springframework.beans.factory.annotation.Autowired;
// COMMAND: Import Spring messaging annotation for WebSocket message mapping
import org.springframework.messaging.handler.annotation.MessageMapping;
// COMMAND: Import Spring messaging annotation for payload binding
import org.springframework.messaging.handler.annotation.Payload;
// COMMAND: Import Spring's WebSocket messaging template for real-time communication
import org.springframework.messaging.simp.SimpMessagingTemplate;
// COMMAND: Import Spring stereotype annotation for controller marking
import org.springframework.stereotype.Controller;

// COMMAND: Import Java security Principal interface for user authentication
import java.security.Principal;
// COMMAND: Import Java HashMap for creating key-value data structures
import java.util.HashMap;
// COMMAND: Import Java Map interface for data mapping
import java.util.Map;
// COMMAND: Import Java Optional for null-safe operations
import java.util.Optional;

// COMMAND: Mark this class as a Spring MVC controller for WebSocket message handling
@Controller
public class VideoControllerCMD {

    // COMMAND: Inject Spring's messaging template for sending WebSocket messages to clients
    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    // COMMAND: Inject UserRepository dependency for database operations on users
    @Autowired
    private UserRepository userRepository;

    // COMMAND: Define WebSocket message handler for video signaling at "/app/video/signal"
    @MessageMapping("/video/signal")
    public void handleSignal(@Payload SignalRequest request, Principal principal) {
        // COMMAND: Check if principal (authenticated user) is null
        if (principal == null) {
            // COMMAND: Log error message when authentication fails for video signal
            System.err.println("Error: Principal is null in handleSignal. Authentication failed for signal: " + request.getType());
            // COMMAND: Exit method early if user is not authenticated
            return;
        }
        // COMMAND: Extract email (username) from authenticated principal
        String senderEmail = principal.getName();
        // COMMAND: Find user in database by email address
        Optional<User> senderOpt = userRepository.findByEmail(senderEmail);
        
        // COMMAND: Check if sender user was not found in database
        if (senderOpt.isEmpty()) return;
        
        // COMMAND: Extract sender's user ID from database result
        Integer senderId = senderOpt.get().getId();

        // COMMAND: Add comment explaining target user lookup logic
        // Find target user to get their email (username for STOMP user destination)
        // COMMAND: Add comment explaining targetUserId assumption
        // Assuming targetUserId in request is the ID as string
        // COMMAND: Start try-catch block for parsing target user ID
        try {
            // COMMAND: Parse target user ID from string to integer
            Integer targetId = Integer.parseInt(request.getTargetUserId());
            // COMMAND: Find target user in database by ID
            Optional<User> targetOpt = userRepository.findById(targetId);
            
            // COMMAND: Check if target user exists in database
            if (targetOpt.isPresent()) {
                // COMMAND: Get target user object from Optional
                User target = targetOpt.get();
                
                // COMMAND: Create HashMap to store signal message data
                Map<String, Object> signalMessage = new HashMap<>();
                // COMMAND: Add sender ID to signal message as string
                signalMessage.put("senderId", senderId.toString());
                // COMMAND: Add signal data (WebRTC offer/answer/ICE) to message
                signalMessage.put("signalData", request.getSignalData());
                // COMMAND: Add signal type (offer/answer/ice-candidate) to message
                signalMessage.put("type", request.getType());

                // COMMAND: Send WebSocket message to target user's personal queue
                messagingTemplate.convertAndSendToUser(
                        // COMMAND: Use target user's email as WebSocket user identifier
                        target.getEmail(),
                        // COMMAND: Send to user's video signal queue
                        "/queue/video/signal",
                        // COMMAND: Send the constructed signal message
                        signalMessage
                );
            }
        // COMMAND: Catch exception when target user ID is not a valid number
        } catch (NumberFormatException e) {
            // COMMAND: Add comment for handling invalid ID (no action taken)
            // Handle invalid ID
        }
    }

    // COMMAND: Define WebSocket message handler for webinar signaling at "/app/webinar/signal"
    @MessageMapping("/webinar/signal")
    public void handleWebinarSignal(@Payload com.peergrid.backend.dto.JoinWebinarRequest request) {
        // COMMAND: Add comment explaining webinar signal broadcasting
        // Broadcast the signal to the specific webinar topic
        // COMMAND: Send message to all subscribers of specific webinar topic
        messagingTemplate.convertAndSend("/topic/webinar/" + request.getWebinarId(), request);
    }
}