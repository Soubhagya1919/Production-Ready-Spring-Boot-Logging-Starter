# 🚀 Microservices Logging Spring Boot Starter

A production-ready Spring Boot starter that provides comprehensive logging capabilities for microservices architectures, including distributed tracing, structured logging, performance monitoring, and security-aware data handling.

## 🌟 **Features**

### **🔗 Distributed Tracing**

- Automatic correlation ID generation and propagation across services
- Support for multiple ID generation strategies (UUID, timestamp-based, short alphanumeric)
- Seamless integration with service mesh and API gateways
- Thread-safe MDC (Mapped Diagnostic Context) management


### **📝 Comprehensive HTTP Logging**

- Detailed request/response logging with configurable payload inclusion
- Smart header filtering with sensitive data redaction
- Client IP tracking with privacy-aware masking
- Performance metrics and slow request detection


### **🎯 Method-Level Logging (AOP)**

- Declarative logging with `@Loggable` annotation
- Configurable argument and return value logging
- Execution time tracking and performance alerts
- Exception handling and error context capture


### **🛡️ Security \& Privacy**

- Automatic sensitive data redaction (passwords, tokens, PII)
- Configurable masking strategies (FULL, PARTIAL, HASH)
- IP address anonymization for GDPR compliance
- Security event logging


### **⚡ High Performance**

- Async logging with LMAX Disruptor for high-throughput scenarios
- Configurable buffer sizes and batching strategies
- Lazy JSON serialization to minimize CPU overhead
- Memory leak prevention with proper resource cleanup


### **📊 Observability \& Metrics**

- Built-in Micrometer metrics integration
- Custom performance dashboards compatibility
- Health check endpoints
- Real-time logging statistics


### **🔧 Production-Ready**

- Environment-specific configurations (dev, staging, prod)
- ELK Stack and Splunk compatible JSON output
- Kubernetes-ready with proper resource management
- Zero-downtime configuration updates


## 📋 **Table of Contents**

- [Quick Start](#-quick-start)
- [Configuration](#-configuration)
- [Usage Examples](#-usage-examples)
- [Log Formats](#-log-formats)
- [Performance Tuning](#-performance-tuning)
- [Security Considerations](#-security-considerations)
- [Integration Guides](#-integration-guides)
- [Troubleshooting](#-troubleshooting)
- [Contributing](#-contributing)


## 🚀 **Quick Start**

### **1. Add Dependency**

#### Maven

```xml
<dependency>
    <groupId>com.yourcompany</groupId>
    <artifactId>microservices-logging-spring-boot-starter</artifactId>
    <version>1.0.0</version>
</dependency>
```


#### Gradle

```groovy
implementation 'com.yourcompany:microservices-logging-spring-boot-starter:1.0.0'
```


### **2. Basic Configuration**

Add to your `application.yml`:

```yaml
spring:
  application:
    name: your-service-name

microservices:
  logging:
    enabled: true
    include-request-response: true
    enable-correlation-id: true
    enable-method-logging: true
```


### **3. Start Using**

**No additional code needed!** HTTP requests and responses are automatically logged.

For method-level logging, simply add the annotation:

```java
@Service
public class UserService {
    
    @Loggable
    public User createUser(CreateUserRequest request) {
        // Your business logic here
        return new User();
    }
}
```

**That's it!** 🎉 You now have comprehensive logging across your microservice.

## ⚙️ **Configuration**

### **Complete Configuration Reference**

```yaml
microservices:
  logging:
    # Core Settings
    enabled: true                              # Enable/disable logging starter
    service-name: ${spring.application.name}   # Service identifier
    environment: ${spring.profiles.active}     # Environment (dev, prod, etc.)
    
    # HTTP Request/Response Logging
    include-request-response: true             # Log HTTP traffic
    include-headers: true                      # Include HTTP headers
    include-sensitive-headers: false           # Include auth headers  
    include-payload: true                      # Include request/response body
    max-payload-length: 1000                   # Max payload chars to log
    
    # Correlation ID Configuration  
    enable-correlation-id: true                # Enable distributed tracing
    correlation-id-header: "X-Correlation-ID" # Header name for correlation ID
    
    # Method-Level Logging (AOP)
    enable-method-logging: true                # Enable @Loggable annotation
    slow-execution-threshold-ms: 5000          # Slow method warning threshold
    
    # Security & Privacy
    sensitive-fields:                          # Fields to redact in logs
      - password
      - authorization  
      - x-api-key
      - token
      - secret
      - ssn
      - credit-card
    
    security:
      enable-data-masking: true                # Enable sensitive data masking
      enable-ip-masking: true                  # Mask client IP addresses
      masking-strategy: PARTIAL                # FULL, PARTIAL, or HASH
      log-security-events: false               # Log security-related events
    
    # Performance Monitoring
    performance:
      enabled: true                            # Enable performance tracking
      slow-query-threshold-ms: 1000            # Database query threshold
      track-memory-usage: true                 # Monitor memory consumption
      track-cpu-usage: true                    # Monitor CPU usage
      max-stack-trace-depth: 3                 # Limit stack trace depth
    
    # Async Logging (Production)
    async:
      enabled: false                           # Enable async logging
      buffer-size: 8192                        # Async buffer size
      worker-threads: 2                        # Background processing threads
    
    # Metrics Integration
    metrics:
      enabled: true                            # Enable Micrometer metrics
      include-custom-metrics: true             # Include custom business metrics
      meter-prefix: "logging"                  # Metrics prefix
```


### **Environment-Specific Configurations**

#### **Development Profile**

```yaml
spring:
  profiles: dev

microservices:
  logging:
    include-payload: true
    max-payload-length: 5000
    sensitive-fields: [password, token]
    security:
      enable-ip-masking: false
      log-security-events: true

logging:
  level:
    com.yourcompany: DEBUG
    root: INFO
```


#### **Production Profile**

```yaml
spring:
  profiles: prod

microservices:
  logging:
    async:
      enabled: true
      buffer-size: 16384
      worker-threads: 4
    security:
      enable-data-masking: true
      enable-ip-masking: true
      masking-strategy: HASH
    performance:
      slow-query-threshold-ms: 500

logging:
  level:
    com.yourcompany: INFO
    root: WARN
  file:
    path: /var/log/app
    name: application.log
```


## 📚 **Usage Examples**

### **1. Basic Service Logging**

```java
@Service
public class OrderService {
    
    private static final Logger logger = LoggerFactory.getLogger(OrderService.class);
    
    // Automatic logging of args, return value, and execution time
    @Loggable(logArgs = true, logResult = true)
    public Order createOrder(CreateOrderRequest request) {
        logger.info("Processing order for customer: {}", request.customerId());
        
        // Business logic here
        Order order = processOrder(request);
        
        logger.info("Order created: {}", order.id());
        return order;
    }
    
    // Performance-sensitive method with minimal logging
    @Loggable(performanceSensitive = true, logArgs = false)
    public List<Order> findOrdersByStatus(OrderStatus status) {
        return orderRepository.findByStatus(status);
    }
    
    // Custom log level
    @Loggable(level = Loggable.LogLevel.DEBUG, value = "Order validation")
    public ValidationResult validateOrder(Order order) {
        // Validation logic
        return new ValidationResult(true, "Order is valid");
    }
}
```


### **2. Controller with Global Exception Handling**

```java
@RestController
@RequestMapping("/api/orders")
public class OrderController {
    
    @PostMapping
    public ResponseEntity<ApiResponse<Order>> createOrder(
            @Valid @RequestBody CreateOrderRequest request) {
        
        Order order = orderService.createOrder(request);
        
        return ResponseEntity.ok(new ApiResponse<>(
            true,
            "Order created successfully", 
            order,
            MDC.get("correlationId") // Include correlation ID in response
        ));
    }
}

@RestControllerAdvice  
public class GlobalExceptionHandler {
    
    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    
    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(ValidationException ex) {
        // Exception details are automatically logged by the aspect
        logger.warn("Validation failed: {}", ex.getMessage());
        
        return ResponseEntity.badRequest().body(new ApiResponse<>(
            false,
            ex.getMessage(),
            null,
            MDC.get("correlationId")
        ));
    }
}
```


### **3. Cross-Service Communication**

When calling other services, correlation IDs are automatically propagated:

```java
@Service
public class NotificationService {
    
    private final RestTemplate restTemplate;
    
    // RestTemplate automatically includes correlation ID in outbound requests
    @Loggable
    public void sendNotification(String userId, NotificationRequest request) {
        String url = "http://notification-service/api/notifications";
        
        // Correlation ID automatically added to headers
        restTemplate.postForEntity(url, request, NotificationResponse.class);
    }
}

// Configuration for automatic header propagation
@Configuration
public class RestTemplateConfig {
    
    @Bean
    public RestTemplate restTemplate() {
        RestTemplate restTemplate = new RestTemplate();
        restTemplate.setInterceptors(List.of(new CorrelationIdInterceptor()));
        return restTemplate;
    }
}
```


## 📄 **Log Formats**

### **Development Logs (Console)**

```
10:28:00.123 [http-nio-8080-exec-1] INFO  [abc123def456] c.e.userservice.service.UserService - Creating user with email: john.doe@example.com
10:28:00.298 [http-nio-8080-exec-1] INFO  [abc123def456] c.y.logging.aspect.LoggingAspect - Method exit: UserService.createUser - Duration: 142ms
```


### **Production Logs (JSON)**

```json
{
  "@timestamp": "2025-01-22T10:28:00.123Z",
  "level": "INFO", 
  "logger": "com.example.userservice.service.UserService",
  "message": "User created successfully",
  "mdc": {
    "correlationId": "abc123def456",
    "traceId": "abc123def456", 
    "serviceName": "user-service",
    "environment": "production"
  },
  "service": "user-service",
  "environment": "production",
  "version": "1.0.0"
}
```


### **Error Logs with Stack Traces**

```json
{
  "@timestamp": "2025-01-22T10:30:15.445Z",
  "level": "ERROR",
  "logger": "com.example.userservice.service.UserService", 
  "message": "Failed to create user",
  "stack_trace": "java.lang.IllegalArgumentException: Invalid email format\n\tat com.example.userservice.service.UserService.validateEmail(UserService.java:156)",
  "mdc": {
    "correlationId": "def456ghi789",
    "errorClass": "IllegalArgumentException",
    "errorMessage": "Invalid email format"
  },
  "service": "user-service",
  "logType": "error"
}
```


## ⚡ **Performance Tuning**

### **High-Throughput Configuration**

```yaml
microservices:
  logging:
    # Enable async logging for production
    async:
      enabled: true
      buffer-size: 32768        # Larger buffer for high throughput
      worker-threads: 4         # More workers for processing
      
    # Optimize payload logging  
    include-payload: true
    max-payload-length: 500     # Smaller payload limit
    
    # Reduce logging verbosity
    include-headers: false
    enable-method-logging: false # Disable for critical paths
    
    performance:
      slow-query-threshold-ms: 100 # Lower threshold for better monitoring
```


### **Memory Optimization**

```yaml
# Logback configuration for memory efficiency
logging:
  pattern:
    file: "%d{ISO8601} [%thread] %-5level [%X{correlationId}] %logger{35} - %msg%n"
  
# Custom logback-spring.xml
<configuration>
  <appender name="ASYNC_FILE" class="ch.qos.logback.classic.AsyncAppender">
    <queueSize>1024</queueSize>
    <discardingThreshold>20</discardingThreshold>
    <maxFlushTime>1000</maxFlushTime>
    <neverBlock>true</neverBlock>
    <appender-ref ref="FILE"/>
  </appender>
</configuration>
```


### **Performance Metrics**

The starter automatically provides these metrics via Micrometer:

- `logging.correlation.id.generated` - Number of correlation IDs generated
- `logging.correlation.id.propagated` - Number of correlation IDs received
- `logging.http.requests.total` - Total HTTP requests logged
- `logging.http.request.duration` - Request duration histogram
- `logging.slow.requests.total` - Count of slow requests
- `logging.errors.total` - Total errors logged


## 🛡️ **Security Considerations**

### **Data Protection**

The starter automatically redacts sensitive information:

```yaml
microservices:
  logging:
    sensitive-fields:
      - password
      - authorization  
      - x-api-key
      - token
      - secret
      - ssn
      - credit-card
      - bank-account
      - social-security
```

**Before Redaction:**

```json
{
  "user": {
    "email": "user@example.com",
    "password": "secretPassword123"
  }
}
```

**After Redaction:**

```json
{
  "user": {
    "email": "user@example.com", 
    "password": "[REDACTED]"
  }
}
```


### **IP Address Masking**

Configure IP masking for privacy compliance:

```yaml
microservices:
  logging:
    security:
      enable-ip-masking: true
      masking-strategy: PARTIAL  # Options: FULL, PARTIAL, HASH

# Results:
# PARTIAL: 192.168.*.* 
# FULL: ***.***.***.**
# HASH: hash:a1b2c3d4
```


### **Security Events**

Enable security event logging for audit trails:

```yaml
microservices:
  logging:
    security:
      log-security-events: true
```

This logs events like:

- Authentication failures
- Authorization denials
- Suspicious request patterns
- Rate limiting triggers


## 🔌 **Integration Guides**

### **ELK Stack Integration**

The JSON output is optimized for Elasticsearch:

```yaml
# Logstash configuration
input {
  beats {
    port => 5044
  }
}

filter {
  if [service] == "user-service" {
    json {
      source => "message"
    }
    
    date {
      match => [ "@timestamp", "ISO8601" ]
    }
  }
}

output {
  elasticsearch {
    hosts => ["elasticsearch:9200"]
    index => "microservices-logs-%{+YYYY.MM.dd}"
  }
}
```


### **Kubernetes Deployment**

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: user-service
spec:
  template:
    spec:
      containers:
      - name: user-service
        image: user-service:latest
        env:
        - name: SPRING_PROFILES_ACTIVE
          value: "prod"
        - name: MICROSERVICES_LOGGING_SERVICE_NAME
          value: "user-service"
        - name: MICROSERVICES_LOGGING_ENVIRONMENT  
          valueFrom:
            fieldRef:
              fieldPath: metadata.namespace
        volumeMounts:
        - name: logs
          mountPath: /var/log/app
      volumes:
      - name: logs
        emptyDir: {}
```


### **Docker Configuration**

```dockerfile
FROM openjdk:17-jre-slim

# Create log directory
RUN mkdir -p /var/log/app

# Copy application
COPY target/user-service.jar app.jar

# Set logging configuration
ENV SPRING_PROFILES_ACTIVE=prod
ENV LOGGING_FILE_PATH=/var/log/app

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app.jar"]
```


### **Prometheus Metrics**

The starter exposes metrics compatible with Prometheus:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: metrics,health,info
  endpoint:
    metrics:
      enabled: true
  metrics:
    export:
      prometheus:
        enabled: true
```

Sample Grafana queries:

```promql
# Request rate
rate(logging_http_requests_total[5m])

# Error rate  
rate(logging_errors_total[5m])

# Request duration 95th percentile
histogram_quantile(0.95, rate(logging_http_request_duration_bucket[5m]))
```


## 🔧 **Troubleshooting**

### **Common Issues**

#### **1. Logs Not Appearing**

**Problem:** No logs are generated despite configuration.

**Solution:**

```yaml
# Check if logging is enabled
microservices:
  logging:
    enabled: true

# Verify log levels
logging:
  level:
    com.yourcompany.logging: DEBUG
    root: INFO
```


#### **2. Correlation IDs Missing**

**Problem:** Correlation IDs not appearing in logs.

**Solution:**

```yaml
# Ensure correlation ID is enabled
microservices:
  logging:
    enable-correlation-id: true
    correlation-id-header: "X-Correlation-ID"

# Check filter registration
logging:
  level:
    com.yourcompany.logging.filter: DEBUG
```


#### **3. High Memory Usage**

**Problem:** Application consuming too much memory.

**Solution:**

```yaml
# Enable async logging
microservices:
  logging:
    async:
      enabled: true
      buffer-size: 1024  # Reduce buffer size
    
    # Reduce payload logging
    max-payload-length: 100
    include-payload: false
```


#### **4. Sensitive Data in Logs**

**Problem:** Passwords or tokens appearing in logs.

**Solution:**

```yaml
microservices:
  logging:
    sensitive-fields:
      - password
      - token
      - authorization
      - your-custom-field
    
    security:
      enable-data-masking: true
```


### **Debug Configuration**

Enable debug logging for the starter:

```yaml
logging:
  level:
    com.yourcompany.logging: DEBUG
```

This provides detailed information about:

- Filter registration
- Configuration loading
- Correlation ID generation
- Performance metrics


### **Health Checks**

The starter provides health indicators:

```bash
# Check application health
curl http://localhost:8080/actuator/health

# Check logging metrics  
curl http://localhost:8080/actuator/metrics/logging.http.requests.total

# View current log levels
curl http://localhost:8080/actuator/loggers
```


### **Performance Monitoring**

Monitor the starter's impact:

```bash
# JVM metrics
curl http://localhost:8080/actuator/metrics/jvm.memory.used

# Custom logging metrics
curl http://localhost:8080/actuator/metrics/logging.correlation.id.generated
```


## 🤝 **Contributing**

We welcome contributions! Please see our [Contributing Guide](CONTRIBUTING.md) for details.

### **Development Setup**

```bash
# Clone repository
git clone https://github.com/yourcompany/microservices-logging-starter.git
cd microservices-logging-starter

# Build project
./mvnw clean install

# Run tests
./mvnw test

# Generate test coverage
./mvnw jacoco:report
```


### **Submitting Changes**

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m 'Add amazing feature'`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

## 📄 **License**

This project is licensed under the Apache License 2.0 - see the [LICENSE](LICENSE) file for details.

## 🆘 **Support**

- 📧 **Email:** support@yourcompany.com
- 💬 **Slack:** [\#logging-starter](https://yourcompany.slack.com/channels/logging-starter)
- 🐛 **Issues:** [GitHub Issues](https://github.com/yourcompany/microservices-logging-starter/issues)
- 📖 **Documentation:** [Wiki](https://github.com/yourcompany/microservices-logging-starter/wiki)


## 🗺️ **Roadmap**

### **Upcoming Features**

- [ ] OpenTelemetry integration
- [ ] Jaeger tracing support
- [ ] Custom log appenders for cloud providers
- [ ] Real-time log streaming
- [ ] Machine learning-powered anomaly detection
- [ ] GraphQL query logging
- [ ] Reactive streams support


### **Version History**

- **v1.0.0** - Initial release with core logging features
- **v1.1.0** - Performance improvements and async logging
- **v1.2.0** - Security enhancements and data masking
- **v2.0.0** - Planned: OpenTelemetry integration

**Made with ❤️ by the Platform Engineering Team**

*Empowering microservices with production-grade logging capabilities.*