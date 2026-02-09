package com.peergrid.backend.config;

// COMMAND: Import Spring configuration annotation to mark this as a configuration class
import org.springframework.context.annotation.Configuration;
// COMMAND: Import Spring dependency injection annotation
import org.springframework.beans.factory.annotation.Autowired;
// COMMAND: Import Spring messaging configuration for message broker setup
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
// COMMAND: Import Spring annotation to indicate non-null parameters
import org.springframework.lang.NonNull;
// COMMAND: Import Spring WebSocket annotation to enable WebSocket message broker
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
// COMMAND: Import Spring WebSocket registry for STOMP endpoint registration
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
// COMMAND: Import Spring WebSocket configurer interface for WebSocket setup
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

// COMMAND: Mark this class as a Spring configuration component
@Configuration
// COMMAND: Enable WebSocket message broker functionality in Spring
@EnableWebSocketMessageBroker
// COMMAND: Define class that implements WebSocket message broker configuration
public class WebSocketConfigCMD implements WebSocketMessageBrokerConfigurer {

    // COMMAND: Inject JWT utility class for token validation
    @Autowired
    private com.peergrid.backend.security.JwtUtil jwtUtil;

    // COMMAND: Inject Spring Security's user details service for authentication
    @Autowired
    private org.springframework.security.core.userdetails.UserDetailsService userDetailsService;

    // COMMAND: Override method to configure message broker destinations and prefixes
    @Override
    public void configureMessageBroker(@NonNull MessageBrokerRegistry config) {
        // COMMAND: Enable simple in-memory broker for "/topic" (broadcast) and "/queue" (point-to-point) destinations
        config.enableSimpleBroker("/topic", "/queue");
        // COMMAND: Set prefix "/app" for messages bound for @MessageMapping methods
        config.setApplicationDestinationPrefixes("/app");
        // COMMAND: Set prefix "/user" for user-specific destinations
        config.setUserDestinationPrefix("/user");
    }

    // COMMAND: Override method to register STOMP endpoints for WebSocket connections
    @Override
    public void registerStompEndpoints(@NonNull StompEndpointRegistry registry) {
        // COMMAND: Add WebSocket endpoint at "/ws" path
        registry.addEndpoint("/ws")
                // COMMAND: Allow connections from any origin (for development - should be restricted in production)
                .setAllowedOriginPatterns("*")
                // COMMAND: Enable SockJS fallback for browsers without WebSocket support
                .withSockJS();
    }

    // COMMAND: Override method to configure client inbound channel with interceptors
    @Override
    public void configureClientInboundChannel(org.springframework.messaging.simp.config.ChannelRegistration registration) {
        // COMMAND: Add interceptor to the inbound channel for message processing
        registration.interceptors(new org.springframework.messaging.support.ChannelInterceptor() {
            // COMMAND: Override method to intercept messages before they are sent to handlers
            @Override
            public org.springframework.messaging.Message<?> preSend(org.springframework.messaging.Message<?> message, org.springframework.messaging.MessageChannel channel) {
                // COMMAND: Get STOMP header accessor from the message to read headers
                org.springframework.messaging.simp.stomp.StompHeaderAccessor accessor =
                        org.springframework.messaging.support.MessageHeaderAccessor.getAccessor(message, org.springframework.messaging.simp.stomp.StompHeaderAccessor.class);

                // COMMAND: Check if accessor is null and return message unchanged if so
                if (accessor == null) {
                    return message;
                }

                // COMMAND: Check if the STOMP command is CONNECT (client connecting to WebSocket)
                if (org.springframework.messaging.simp.stomp.StompCommand.CONNECT.equals(accessor.getCommand())) {
                    // COMMAND: Log that a STOMP connect request was received
                    System.out.println("STOMP Connect Request Received");
                    // COMMAND: Extract Authorization header from STOMP headers
                    String authorizationHeader = accessor.getFirstNativeHeader("Authorization");
                    // COMMAND: Log the authorization header value for debugging
                    System.out.println("Authorization Header: " + authorizationHeader);

                    // COMMAND: Check if authorization header exists and starts with "Bearer "
                    if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
                        // COMMAND: Extract JWT token by removing "Bearer " prefix
                        String jwt = authorizationHeader.substring(7);
                        // COMMAND: Start try-catch block for JWT processing
                        try {
                            // COMMAND: Extract username from JWT token using JWT utility
                            String username = jwtUtil.extractUsername(jwt);
                            // COMMAND: Log the extracted username for debugging
                            System.out.println("Extracted Username: " + username);
                            // COMMAND: Check if username was successfully extracted
                            if (username != null) {
                                // COMMAND: Load user details from database using username
                                org.springframework.security.core.userdetails.UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                                // COMMAND: Validate JWT token against user details
                                if (jwtUtil.validateToken(jwt, userDetails.getUsername())) {
                                    // COMMAND: Create authentication token with user details and authorities
                                    org.springframework.security.authentication.UsernamePasswordAuthenticationToken authentication =
                                            new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                                                    userDetails, null, userDetails.getAuthorities());
                                    // COMMAND: Set authenticated user in STOMP session
                                    accessor.setUser(authentication);
                                    // COMMAND: Log successful authentication
                                    System.out.println("User Authenticated and Set: " + username);
                                } else {
                                    // COMMAND: Log token validation failure
                                    System.out.println("Token validation failed");
                                }
                            }
                        // COMMAND: Catch expired JWT token exception
                        } catch (io.jsonwebtoken.ExpiredJwtException e) {
                            // COMMAND: Log token expiration error
                            System.out.println("Token expired: " + e.getMessage());
                        // COMMAND: Catch any other JWT processing exceptions
                        } catch (Exception e) {
                            // COMMAND: Log general token processing error
                            System.out.println("Token processing error: " + e.getMessage());
                            // COMMAND: Print full stack trace for debugging
                            e.printStackTrace();
                        }
                    } else {
                        // COMMAND: Log when no valid authorization header is found
                        System.out.println("No valid Authorization header found");
                    }
                // COMMAND: Check if the STOMP command is SEND (client sending a message)
                } else if (org.springframework.messaging.simp.stomp.StompCommand.SEND.equals(accessor.getCommand())) {
                    // COMMAND: Log SEND command received with user information
                    System.out.println("STOMP SEND Received. User: " + accessor.getUser());
                    // COMMAND: Check if user is null and log warning
                    if (accessor.getUser() == null) {
                        System.out.println("WARNING: User is null on SEND frame!");
                    }
                }
                // COMMAND: Return the message to continue processing
                return message;
            }
        });
    }
}