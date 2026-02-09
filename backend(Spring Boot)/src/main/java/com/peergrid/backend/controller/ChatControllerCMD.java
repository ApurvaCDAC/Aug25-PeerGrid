package com.peergrid.backend.controller;

// COMMAND: Import DTO class for handling message send requests from frontend
import com.peergrid.backend.dto.SendMessageRequest;
// COMMAND: Import Message entity class that represents chat messages in database
import com.peergrid.backend.entity.Message;
// COMMAND: Import User entity class that represents users in the system
import com.peergrid.backend.entity.User;
// COMMAND: Import repository interface for database operations on Message entity
import com.peergrid.backend.repository.MessageRepository;
// COMMAND: Import repository interface for database operations on User entity
import com.peergrid.backend.repository.UserRepository;
// COMMAND: Import Spring's dependency injection annotation
import org.springframework.beans.factory.annotation.Autowired;
// COMMAND: Import Spring's HTTP response wrapper for REST API responses
import org.springframework.http.ResponseEntity;
// COMMAND: Import Spring's WebSocket messaging template for real-time communication
import org.springframework.messaging.simp.SimpMessagingTemplate;
// COMMAND: Import Spring Security's authentication interface for user verification
import org.springframework.security.core.Authentication;
// COMMAND: Import Spring Security's context holder to access current user session
import org.springframework.security.core.context.SecurityContextHolder;
// COMMAND: Import Spring Web annotations for REST controller functionality
import org.springframework.web.bind.annotation.*;

// COMMAND: Import Java time utilities for handling message timestamps
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
// COMMAND: Import Java collections for data manipulation and storage
import java.util.*;
import java.util.stream.Collectors;

// COMMAND: Mark this class as a REST controller to handle HTTP requests
@RestController
// COMMAND: Set base URL mapping for all endpoints in this controller to "/api/chat"
@RequestMapping("/api/chat")
// COMMAND: Enable Cross-Origin Resource Sharing to allow frontend communication
@CrossOrigin(origins = "*")
public class ChatControllerCMD {

    // COMMAND: Inject MessageRepository dependency for database operations on messages
    @Autowired
    private MessageRepository messageRepository;

    // COMMAND: Inject UserRepository dependency for database operations on users
    @Autowired
    private UserRepository userRepository;

    // COMMAND: Inject SimpMessagingTemplate for sending WebSocket messages to clients
    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    // COMMAND: Define private method to get currently authenticated user from security context
    private User getAuthenticatedUser() {
        // COMMAND: Get authentication object from Spring Security context
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        // COMMAND: Extract email (username) from authentication object
        String email = auth.getName();
        // COMMAND: Find user by email in database, throw exception if not found
        return userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
    }

    // COMMAND: Define GET endpoint at "/conversations" to retrieve user's chat conversations
    @GetMapping("/conversations")
    public ResponseEntity<List<Map<String, Object>>> getConversations() {
        // COMMAND: Get the currently authenticated user
        User user = getAuthenticatedUser();
        // COMMAND: Extract user ID for database queries
        Integer userId = user.getId();

        // COMMAND: Retrieve all messages from database and filter for current user's conversations
        List<Message> messages = messageRepository.findAll().stream()
                // COMMAND: Filter messages where current user is either sender or receiver
                .filter(m -> m.getSender().getId().equals(userId) || m.getReceiver().getId().equals(userId))
                // COMMAND: Sort messages by timestamp in descending order (newest first)
                .sorted((m1, m2) -> m2.getTimestamp().compareTo(m1.getTimestamp()))
                // COMMAND: Collect filtered and sorted messages into a list
                .collect(Collectors.toList());

        // COMMAND: Create map to store latest message for each conversation partner
        Map<Integer, Message> latestMessages = new LinkedHashMap<>();
        // COMMAND: Iterate through messages to find latest message per conversation
        for (Message m : messages) {
            // COMMAND: Determine the other user ID (conversation partner)
            Integer otherId = m.getSender().getId().equals(userId) ? m.getReceiver().getId() : m.getSender().getId();
            // COMMAND: Store message only if no previous message exists for this partner
            latestMessages.putIfAbsent(otherId, m);
        }

        // COMMAND: Create list to store formatted conversation data for frontend
        List<Map<String, Object>> conversations = new ArrayList<>();
        // COMMAND: Iterate through latest messages to build conversation list
        for (Map.Entry<Integer, Message> entry : latestMessages.entrySet()) {
            // COMMAND: Get the message object from map entry
            Message m = entry.getValue();
            // COMMAND: Determine the other user (conversation partner)
            User otherUser = m.getSender().getId().equals(userId) ? m.getReceiver() : m.getSender();
            
            // COMMAND: Create map to store conversation data for frontend
            Map<String, Object> map = new HashMap<>();
            // COMMAND: Add other user's ID to conversation data
            map.put("id", otherUser.getId());
            // COMMAND: Add other user's name to conversation data
            map.put("name", otherUser.getName());
            
            // COMMAND: Generate avatar initials from user's name
            String initials = Arrays.stream(otherUser.getName().split(" "))
                    // COMMAND: Take first character of each name part
                    .map(n -> n.substring(0, 1))
                    // COMMAND: Join initials together
                    .collect(Collectors.joining());
            // COMMAND: Add generated initials as avatar to conversation data
            map.put("avatar", initials);
            
            // COMMAND: Add last message content to conversation data
            map.put("lastMessage", m.getContent());
            // COMMAND: Format timestamp and add to conversation data
            map.put("time", m.getTimestamp().format(DateTimeFormatter.ofPattern("h:mm a")));
            // COMMAND: Set online status (hardcoded to false for now)
            map.put("online", false);
            
            // COMMAND: Add formatted conversation to the list
            conversations.add(map);
        }

        // COMMAND: Return conversations list wrapped in HTTP 200 OK response
        return ResponseEntity.ok(conversations);
    }

    // COMMAND: Define GET endpoint to retrieve messages between current user and another user
    @GetMapping("/messages/{otherUserId}")
    public ResponseEntity<List<Map<String, Object>>> getMessages(@PathVariable Integer otherUserId) {
        // COMMAND: Get the currently authenticated user
        User user = getAuthenticatedUser();
        // COMMAND: Extract current user's ID
        Integer userId = user.getId();

        // COMMAND: Retrieve and format messages between current user and specified user
        List<Map<String, Object>> messages = messageRepository.findAll().stream()
                // COMMAND: Filter messages between current user and target user (both directions)
                .filter(m -> (m.getSender().getId().equals(userId) && m.getReceiver().getId().equals(otherUserId)) ||
                             (m.getSender().getId().equals(otherUserId) && m.getReceiver().getId().equals(userId)))
                // COMMAND: Sort messages by timestamp in ascending order (oldest first)
                .sorted(Comparator.comparing(Message::getTimestamp))
                // COMMAND: Transform each message into frontend-friendly format
                .map(m -> {
                    // COMMAND: Create map to store formatted message data
                    Map<String, Object> map = new HashMap<>();
                    // COMMAND: Add message ID to formatted data
                    map.put("id", m.getId());
                    // COMMAND: Determine if message was sent by current user or other user
                    map.put("sender", m.getSender().getId().equals(userId) ? "me" : "them");
                    // COMMAND: Add message content to formatted data
                    map.put("text", m.getContent());
                    // COMMAND: Format timestamp and add to message data
                    map.put("time", m.getTimestamp().format(DateTimeFormatter.ofPattern("h:mm a")));
                    // COMMAND: Return the formatted message map
                    return map;
                })
                // COMMAND: Collect all formatted messages into a list
                .collect(Collectors.toList());

        // COMMAND: Return messages list wrapped in HTTP 200 OK response
        return ResponseEntity.ok(messages);
    }

    // COMMAND: Define POST endpoint to send a new message
    @PostMapping("/send")
    public ResponseEntity<Map<String, Object>> sendMessage(@RequestBody SendMessageRequest request) {
        // COMMAND: Validate that receiver ID is provided in request
        if (request.getReceiverId() == null) throw new RuntimeException("Receiver ID is required");
        // COMMAND: Get the currently authenticated user (message sender)
        User user = getAuthenticatedUser();
        // COMMAND: Find receiver user by ID, throw exception if not found
        User receiver = userRepository.findById(Objects.requireNonNull(request.getReceiverId())).orElseThrow(() -> new RuntimeException("Receiver not found"));

        // COMMAND: Create new Message entity object
        Message message = new Message();
        // COMMAND: Set current user as message sender
        message.setSender(user);
        // COMMAND: Set target user as message receiver
        message.setReceiver(receiver);
        // COMMAND: Set message content from request
        message.setContent(request.getContent());
        // COMMAND: Set current timestamp for the message
        message.setTimestamp(LocalDateTime.now());
        
        // COMMAND: Save message to database
        messageRepository.save(message);

        // COMMAND: Save message to database again (duplicate line - should be removed)
        messageRepository.save(message);
        // COMMAND: Create WebSocket message map for real-time notification
        Map<String, Object> wsMessage = new HashMap<>();
        // COMMAND: Add message ID to WebSocket message
        wsMessage.put("id", message.getId());
        // COMMAND: Set sender as "them" from receiver's perspective
        wsMessage.put("sender", "them");
        // COMMAND: Add message content to WebSocket message
        wsMessage.put("text", message.getContent());
        // COMMAND: Format timestamp and add to WebSocket message
        wsMessage.put("time", message.getTimestamp().format(DateTimeFormatter.ofPattern("h:mm a")));
        // COMMAND: Add sender ID to WebSocket message
        wsMessage.put("senderId", user.getId());

        // COMMAND: Add sender ID to WebSocket message again (duplicate line)
        wsMessage.put("senderId", user.getId());
        // COMMAND: Send real-time notification to receiver if email exists
        if (receiver.getEmail() != null) {
            // COMMAND: Send WebSocket message to receiver's personal queue
            messagingTemplate.convertAndSendToUser(
                    Objects.requireNonNull(receiver.getEmail()),
                    "/queue/messages",
                    wsMessage
            );
        }

        // COMMAND: Create response map for the sender
        Map<String, Object> response = new HashMap<>();
        // COMMAND: Add message ID to response
        response.put("id", message.getId());
        // COMMAND: Set sender as "me" from sender's perspective
        response.put("sender", "me");
        // COMMAND: Add message content to response
        response.put("text", message.getContent());
        // COMMAND: Check if timestamp exists before formatting
        if (message.getTimestamp() != null) {
            // COMMAND: Format timestamp and add to response
            response.put("time", message.getTimestamp().format(DateTimeFormatter.ofPattern("h:mm a")));
        } else {
            // COMMAND: Set empty time if timestamp is null
            response.put("time", "");
        }

        // COMMAND: Return response wrapped in HTTP 200 OK response
        return ResponseEntity.ok(response);
    }
}