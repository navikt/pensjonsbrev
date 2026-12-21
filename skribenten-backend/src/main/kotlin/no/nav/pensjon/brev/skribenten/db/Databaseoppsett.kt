package no.nav.pensjon.brev.skribenten.db

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.*
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.*
import com.typesafe.config.Config
import com.zaxxer.hikari.*
import no.nav.pensjon.brev.skribenten.DatabaseConfig
import no.nav.pensjon.brev.skribenten.kryptering.EncryptedByteArray
import no.nav.brev.brevbaker.serialization.LetterMarkupV1JacksonModule
import no.nav.pensjon.brev.skribenten.kryptering.KrypteringService
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.dao.id.IdTable
import org.jetbrains.exposed.v1.core.statements.api.RowApi
import org.slf4j.LoggerFactory
import java.util.concurrent.atomic.AtomicBoolean
import javax.sql.DataSource
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

val databaseReady: AtomicBoolean = AtomicBoolean(false)


internal val databaseObjectMapper: ObjectMapper = jacksonObjectMapper().apply {
    registerModule(JavaTimeModule())
    registerModule(LetterMarkupV1JacksonModule)
    disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
    disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
}

class DatabaseJsonDeserializeException(cause: JacksonException): Exception("Failed to deserialize json-column from database", cause)

internal inline fun <reified T> IdTable<*>.readJsonString(json: String): T =
    try {
        databaseObjectMapper.readValue<T>(json)
    } catch (e: JacksonException) {
        throw DatabaseJsonDeserializeException(e)
    }

internal class KryptertColumnType<T : Any>(
    private val serialiser: (T) -> ByteArray,
    private val deserialiser: (ByteArray) -> T,
) : ColumnType<T>() {
    private val binary = BasicBinaryColumnType()

    override fun sqlType(): String = binary.sqlType()

    override fun readObject(rs: RowApi, index: Int): Any? =
        binary.readObject(rs, index)?.let { EncryptedByteArray(binary.valueFromDB(it)) }

    @Suppress("UNCHECKED_CAST")
    override fun valueFromDB(value: Any): T = when (value) {
        is EncryptedByteArray -> deserialiser(KrypteringService.dekrypter(value))
        else -> value as T
    }

    override fun notNullValueToDB(value: T): Any = KrypteringService.krypter(serialiser(value)).bytes
}

internal fun Table.kryptert(name: String): Column<ByteArray> =
    registerColumn(name, KryptertColumnType<ByteArray>(serialiser = { it }, deserialiser = { it }))

internal inline fun <reified T : Any> Table.kryptertDto(name: String): Column<T> =
    registerColumn(name, KryptertColumnType(databaseObjectMapper::writeValueAsBytes) { readJsonBinary<T>(it) })

internal inline fun <reified T : Any> Table.readJsonBinary(json: ByteArray): T =
    try {
        databaseObjectMapper.readValue<T>(json)
    } catch (e: JacksonException) {
        throw DatabaseJsonDeserializeException(e)
    }

interface DatabaseSettings {
    val database: DatabaseConfig
}

private val logger = LoggerFactory.getLogger("databaseoppsett")

fun dataSourceFactory(config: DatabaseSettings): HikariDataSource = with(config.database) {
    try {
        initDatabase(
            jdbcUrl = "jdbc:postgresql://$host:$port/$name",
            username = username,
            password = password,
            maxPoolSize = maxPoolSize,
        )
    } catch (e: Exception) {
        logger.error("Database startup failed", e)
        throw e
    }
}

fun initDatabase(jdbcUrl: String, username: String, password: String, maxPoolSize: Int = 2): HikariDataSource =
    HikariDataSource(HikariConfig().apply {
        this.jdbcUrl = jdbcUrl
        this.username = username
        this.password = password
        this.initializationFailTimeout = 6000
        maximumPoolSize = maxPoolSize
        // Cloud SQL/proxy kan lukke inaktive forbindelser før Hikari sin default maxLifetime (30 min),
        // som gir "Failed to validate connection ... This connection has been closed".
        // Poolen er bevisst fixed-size (minimumIdle == maximumPoolSize), så idleTimeout settes ikke.
        maxLifetime = 10.minutes.inWholeMilliseconds
        keepaliveTime = 2.minutes.inWholeMilliseconds
        connectionTimeout = 5.seconds.inWholeMilliseconds
        validationTimeout = 3.seconds.inWholeMilliseconds
        // Logger stacktrace når en tilkobling holdes lenge, f.eks. under kall til eksterne tjenester i en transaksjon.
        leakDetectionThreshold = 10.seconds.inWholeMilliseconds
        validate()
    }).also { konfigurerFlyway(it) }


private fun konfigurerFlyway(dataSource: DataSource) = Flyway
    .configure()
    .dataSource(dataSource)
    .baselineOnMigrate(true)
    .validateMigrationNaming(true)
    .load()
    .migrate()


private fun createJdbcUrl(config: Config): String =
    with(config) {
        val url = getString("host")
        val port = getString("port")
        val dbName = getString("name")
        return "jdbc:postgresql://$url:$port/$dbName"
    }