FROM maven:3.8.4-openjdk-17-slim

RUN apt update && apt install -y \
    dnsutils \
    wget \
    vim \
    nano \
    inetutils-ping \
    telnet \
    curl \
    nmap \
    dumb-init

RUN java -version

RUN mkdir /app
COPY . /app
WORKDIR /app

RUN mvn clean package -DskipTests

EXPOSE 8080

ENTRYPOINT ["/usr/bin/dumb-init", "--"]
CMD ["java", "-Duser.timezone=CAT", "-jar", "/app/target/forex-aggregator-0.0.1-SNAPSHOT.jar"]
