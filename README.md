# EasyVCR

[![CI](https://github.com/EasyPost/easyvcr-java/workflows/CI/badge.svg)](https://github.com/EasyPost/easyvcr-java/actions?query=workflow%3ACI)
[![codecov](https://codecov.io/gh/EasyPost/easyvcr-java/graph/badge.svg?token=XJ467W6W8V)](https://codecov.io/gh/EasyPost/easyvcr-java)
[![Maven Central](https://img.shields.io/maven-central/v/com.easypost/easyvcr?label=Maven%20Central)](https://central.sonatype.dev/search?q=easyvcr)

EasyVCR is a library for recording and replaying HTTP interactions in your test suite.

This can be useful for speeding up your test suite, or for running your tests on a CI server which doesn't have connectivity to the HTTP endpoints you need to interact with.

## Install

### Maven

Add this to your project's POM:

```xml
<dependency>
  <groupId>com.easypost</groupId>
  <artifactId>easyvcr</artifactId>
  <version>0.5.3</version>
</dependency>
```

### Gradle

Add this to your project's build file:

```groovy
implementation "com.easypost:easyvcr:0.5.3"
```

## Supported HTTP Clients

- Java 8's [HttpUrlConnection](https://docs.oracle.com/javase/8/docs/api/java/net/HttpURLConnection.html)

## How to use EasyVCR

### Step 1

Run your test suite locally against a real HTTP endpoint in recording mode

```java
import com.easypost.easyvcr;
import com.easypost.easyvcr.Cassette;
import com.easypost.easyvcr.Mode;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableHttpsURLConnection;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableURL;

public class Example {
    public static void main(String[] args) {

        // Create a cassette to handle HTTP interactions
        Cassette cassette = new Cassette("path/to/cassettes", "my_cassette");

        // create a RecordableURL using the cassette
        RecordableURL recordableURL = new RecordableURL("https://www.example.com", cassette, Mode.Record);

        // open the connection to get a Http(s)URLConnection
        RecordableHttpsURLConnection connection = recordableURL.openConnectionSecure();

        // A RecordableHttp(s)URLConnection extends a normal Http(s)URLConnection, so you can use it as you would a normal Http(s)URLConnection
        connection.setConnectTimeout(1000);
        connection.connect();
        int responseCode = connection.getResponseCode();
    }
}
```

Real HTTP calls will be made and recorded to the cassette file.

### Step 2

Switch to replay mode:

```java
import com.easypost.easyvcr;
import com.easypost.easyvcr.Cassette;
import com.easypost.easyvcr.Mode;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableHttpsURLConnection;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableURL;

public class Example {
    public static void main(String[] args) {

        // Create a cassette to handle HTTP interactions
        Cassette cassette = new Cassette("path/to/cassettes", "my_cassette");

        // create a RecordableURL using the cassette
        RecordableURL recordableURL = new RecordableURL("https://www.example.com", cassette, Mode.Replay);

        // open the connection to get a Http(s)URLConnection
        RecordableHttpsURLConnection connection = recordableURL.openConnectionSecure();

        // A RecordableHttp(s)URLConnection extends a normal Http(s)URLConnection, so you can use it as you would a normal Http(s)URLConnection
        int responseCode = connection.getResponseCode();
    }
}
```

Now when tests are run, no real HTTP calls will be made. Instead, the HTTP responses will be replayed from the cassette file.

### Available modes

- `Mode.Auto`:  Play back a request if it has been recorded before, or record a new one if not. (default mode for `VCR`)
- `Mode.Record`: Record a request, including overwriting any existing matching recording.
- `Mode.Replay`: Replay a request. Throws an exception if no matching recording is found.
- `Mode.Bypass`:  Do not record or replay any requests (client will behave like a normal HttpClient).

## Features

`EasyVCR` comes with a number of features, many of which can be customized via the `AdvancedOptions` class.

### Censoring

Censor sensitive data in the request and response, such as API keys and auth tokens.

Can censor:

- Request and response headers (via key name)
- Request and response bodies (via key name) (JSON only)
- Request query parameters (via key name)
- Request URL path elements (via regex pattern matching)
- Well-known credentials, such as EasyPost API keys, wherever they are (via `SecretCensorElement`)

**Default**: Headers that contain credentials (`Authorization`, `Cookie`, `Proxy-Authorization`, `Set-Cookie` and
`X-Api-Key`) are censored. URLs and bodies are not.

Setting your own censors replaces the default. Start from `Censors.regular()` to add to it, or use `new Censors()` to not
censor anything. Use `Censors.strict()` to also censor common credentials in URLs and bodies.

`SecretCensorElement` is a safety net for credentials in unexpected places. It can't recognize passwords or other
free-form secrets, so censor those by key, along with any personal information (e.g. names, emails, addresses). Always
review cassettes before committing them.

```java
import com.easypost.easyvcr;
import com.easypost.easyvcr.AdvancedSettings;
import com.easypost.easyvcr.Cassette;
import com.easypost.easyvcr.CensorElement;
import com.easypost.easyvcr.Censors;
import com.easypost.easyvcr.Mode;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableHttpsURLConnection;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableURL;

import java.util.ArrayList;

public class Example {
    public static void main(String[] args) {
        Cassette cassette = new Cassette("path/to/cassettes", "my_cassette");

        AdvancedSettings advancedSettings = new AdvancedSettings();
        
        List<String> headersToCensor = new ArrayList<>();
        headersToCensor.add("X-Custom-Token"); // Hide the X-Custom-Token header, in addition to the default ones
        advancedSettings.censors = Censors.regular().censorHeadersByKeys(headersToCensor);
        advancedSettings.censors.censorBodyElements(new ArrayList<>() {{
            add(new CensorElement("table", true)); // Hide the table element (case-sensitive) in the request and response body
        }});
        advancedSettings.censors.censorPathElementsByPattern(new ArrayList<>() {{
            add(".*\\d{4}.*"); // Hide any path element that contains 4 digits
        }});
        
        // or
        advancedSettings.censors =
                Censors.strict(); // use the built-in strict censoring mode (hides common sensitive data)

        RecordableURL recordableURL =
                new RecordableURL("https://www.example.com", cassette, Mode.Replay, advancedSettings);

        RecordableHttpsURLConnection connection = recordableURL.openConnectionSecure();
    }
}
```

### Delay

Simulate a delay when replaying a recorded request, either using a specified delay or the original request duration.

**Default**: *No delay*

```java
import com.easypost.easyvcr;
import com.easypost.easyvcr.AdvancedSettings;
import com.easypost.easyvcr.Cassette;
import com.easypost.easyvcr.Mode;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableHttpsURLConnection;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableURL;

public class Example {
    public static void main(String[] args) {
        Cassette cassette = new Cassette("path/to/cassettes", "my_cassette");
        
        AdvancedSettings advancedSettings = new AdvancedSettings();
        advancedSettings.manualDelay = 1000; // Simulate a delay of 1000 milliseconds when replaying
        advancedSettings.simulateDelay = true; // Simulate a delay of the original request duration when replaying (overrides manualDelay)
        
        RecordableURL recordableURL = new RecordableURL("https://www.example.com", cassette, Mode.Replay, advancedSettings);
        
        RecordableHttpsURLConnection connection = recordableURL.openConnectionSecure();
    }
}
```

### Expiration

Set expiration dates for recorded requests, and decide what to do with expired recordings.

**Default**: *No expiration*

```java
import com.easypost.easyvcr;
import com.easypost.easyvcr.AdvancedSettings;
import com.easypost.easyvcr.Cassette;
import com.easypost.easyvcr.ExpirationActions;
import com.easypost.easyvcr.Mode;
import com.easypost.easyvcr.TimeFrame;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableHttpsURLConnection;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableURL;

public class Example {
    public static void main(String[] args) {
        Cassette cassette = new Cassette("path/to/cassettes", "my_cassette");

        AdvancedSettings advancedSettings = new AdvancedSettings();
        advancedSettings.timeFrame = 
                new TimeFrame(30, 0, 0, 0); // Any matching request is considered expired if it was recorded more than 30 days ago
        // or
        advancedSettings.timeFrame =
                TimeFrame.months12(); // Any matching request is considered expired if it was recorded more than a year ago
        advancedSettings.whenExpired = ExpirationActions.ThrowException; // Throw exception if the recording is expired

        RecordableURL recordableURL =
                new RecordableURL("https://www.example.com", cassette, Mode.Replay, advancedSettings);

        RecordableHttpsURLConnection connection = recordableURL.openConnectionSecure();
    }
}
```

### Matching

Customize how a recorded request is determined to be a match to the current request.

**Default**: *Method and full URL must match*

```java
import com.easypost.easyvcr;
import com.easypost.easyvcr.AdvancedSettings;
import com.easypost.easyvcr.Cassette;
import com.easypost.easyvcr.MatchRules;
import com.easypost.easyvcr.Mode;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableHttpsURLConnection;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableURL;

public class Example {
    public static void main(String[] args) {
        Cassette cassette = new Cassette("path/to/cassettes", "my_cassette");

        AdvancedSettings advancedSettings = new AdvancedSettings();
        advancedSettings.matchRules = new MatchRules().byBody().byHeader("X-My-Header"); // Match recorded requests by request body (i.e. POST data) and a specific header
        // or
        advancedSettings.matchRules = MatchRules.strict(); // use the built-in strict matching mode (matches by method, full URL and request body; useful for POST/PATCH/PUT requests)
        
        RecordableURL recordableURL =
                new RecordableURL("https://www.example.com", cassette, Mode.Replay, advancedSettings);

        RecordableHttpsURLConnection connection = recordableURL.openConnectionSecure();
    }
}
```

### Logging

Have EasyVCR integrate with your custom logger to log warnings and errors.

**Default**: *Logs to console*

```java
import com.easypost.easyvcr;
import com.easypost.easyvcr.AdvancedSettings;
import com.easypost.easyvcr.Cassette;
import com.easypost.easyvcr.MatchRules;
import com.easypost.easyvcr.Mode;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableHttpsURLConnection;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableURL;

public class Example {
    public static void main(String[] args) {
        Cassette cassette = new Cassette("path/to/cassettes", "my_cassette");

        AdvancedSettings advancedSettings = new AdvancedSettings();
        advancedSettings.logger = new MyCustomLogger(); // Have EasyVCR use your custom logger when making log entries
        RecordableURL recordableURL =
                new RecordableURL("https://www.example.com", cassette, Mode.Replay, advancedSettings);

        RecordableHttpsURLConnection connection = recordableURL.openConnectionSecure();
    }
}
```

## VCR

In addition to individual recordable HttpClient instances, `EasyVCR` also offers a built-in VCR, which can be used to easily switch between multiple cassettes and/or modes. Any advanced settings applied to the VCR will be applied on every request made using the VCR's HTTP client.

```java
import com.easypost.easyvcr;
import com.easypost.easyvcr.AdvancedSettings;
import com.easypost.easyvcr.Cassette;
import com.easypost.easyvcr.Censors;
import com.easypost.easyvcr.Mode;
import com.easypost.easyvcr.VCR;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableHttpsURLConnection;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableURL;

public class Example {
    public static void main(String[] args) {
        AdvancedSettings advancedSettings = new AdvancedSettings();
        List<String> censoredQueryParams = new ArrayList<String>();
        censoredQueryParams.add("api_key"); // hide the api_key query parameter
        advancedSettings.censors = new Censors().hideQueryParameter(censoredQueryParams);

        // Create a VCR with the advanced settings applied
        VCR vcr = new VCR(advancedSettings);

        // Create a cassette and add it to the VCR
        Cassette cassette = new Cassette("path/to/cassettes", "my_cassette");
        vcr.insert(cassette);
        
        // Set the VCR to record mode
        vcr.record();
        
        // Get a RecordableURL instance from the VCR
        RecordableURL recordableURL = vcr.getHttpUrlConnection("https://www.example.com");

        // Use the client as you would normally.
        RecordableHttpsURLConnection connection = recordableURL.openConnectionSecure();
        connection.connect();

        // Remove the cassette from the VCR            
        vcr.eject();
    }
}
```

## Development

### Tests

```bash
# Build project
just install

# Run tests
just build test

# Run tests with coverage
just coverage
```

### Testing

The test suite in this project was specifically built to produce consistent results on every run, regardless of when they run or who is running them.

The cassettes used in the test suite are stored in a "cassettes" directory in the project root. Most of the cassettes produced by the test suite are erased and recreated on each run. Nevertheless, the test suite may complain if the cassettes are not present, so please do not delete them manually.

#### Credit

- [C# EasyVCR](https://github.com/EasyPost/easyvcr-csharp), upon which this library is based
- [Scotch by Martin Leech](https://github.com/mleech/scotch), whose core functionality inspired the C# version of EasyVCR
