package no.nav.brev.skjema

import no.nav.brev.skjema.SkjemaField.Kind
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.properties.PropertyDelegateProvider
import kotlin.properties.ReadOnlyProperty

abstract class SkjemaFields {
    typealias Delegate<T> = PropertyDelegateProvider<SkjemaFields, ReadOnlyProperty<SkjemaFields, T>>

    private val registered = mutableListOf<SkjemaField>()

    fun fields(): List<SkjemaField> = registered.toList()

    fun validate(): List<SkjemaValidationError> = validate(prefix = "")

    protected fun text(
        value: String?,
        required: Boolean = false,
        maxLength: Int? = null,
        pattern: SkjemaField.Pattern? = null,
    ): Delegate<String?> = scalar(value, required, Kind.Text(maxLength, pattern))

    protected fun multiline(
        value: String?,
        required: Boolean = false,
        lines: Int,
        lineLength: Int,
        pattern: SkjemaField.Pattern? = null,
    ): Delegate<String?> = scalar(value, required, Kind.Multiline(lines, lineLength, pattern))

    protected fun number(value: BigDecimal?, required: Boolean = false): Delegate<BigDecimal?> =
        scalar(value, required, Kind.Number)

    protected fun date(value: LocalDate?, required: Boolean = false): Delegate<LocalDate?> =
        scalar(value, required, Kind.Date)

    protected fun bool(value: Boolean, required: Boolean = false): Delegate<Boolean> =
        register(value) { name -> SkjemaField.Scalar(name, required, Kind.Bool, value) }

    protected inline fun <reified E : Enum<E>> choice(value: E?, required: Boolean = false): Delegate<E?> =
        register(value) { name -> SkjemaField.Scalar(name, required, Kind.Choice(options(enumValues<E>())), value) }

    protected fun <G : SkjemaFields> group(value: G): Delegate<G> =
        register(value) { name -> SkjemaField.Group(name, value) }

    protected fun <G : SkjemaFields> list(value: List<G>, capacity: Int, empty: () -> G): Delegate<List<G>> {
        require(capacity > 0) { "Kapasitet må være positiv" }
        return register(value) { name -> SkjemaField.Repeated(name, capacity, value, empty()) }
    }

    private fun <T : Any> scalar(value: T?, required: Boolean, kind: Kind<T>): Delegate<T?> =
        register(value) { name -> SkjemaField.Scalar(name, required, kind, value) }

    @PublishedApi
    internal fun options(constants: Array<out Enum<*>>): List<Kind.Choice.Option> =
        constants.map { Kind.Choice.Option(it.name, (it as? SkjemaDisplayName)?.displayName ?: it.name) }

    @PublishedApi
    internal fun <T> register(value: T, field: (String) -> SkjemaField): Delegate<T> =
        PropertyDelegateProvider { _, property ->
            registered += field(property.name)
            ReadOnlyProperty { _, _ -> value }
        }

    private fun validate(prefix: String): List<SkjemaValidationError> =
        registered.flatMap { field ->
            val path = prefix + field.name
            when (field) {
                is SkjemaField.Scalar<*> -> field.errors().map { SkjemaValidationError(path, it) }
                is SkjemaField.Group -> field.fields.validate("$path.")
                is SkjemaField.Repeated -> field.rows.flatMapIndexed { index, row -> row.validate("$path[$index].") }
            }
        }

    override fun equals(other: Any?): Boolean =
        other is SkjemaFields && other.javaClass == javaClass && other.registered == registered

    override fun hashCode(): Int = registered.hashCode()

    override fun toString(): String =
        registered.joinToString(prefix = "${javaClass.simpleName}(", postfix = ")") { "${it.name}=${it.display()}" }

    private fun SkjemaField.display(): Any? = when (this) {
        is SkjemaField.Scalar<*> -> value
        is SkjemaField.Group -> fields
        is SkjemaField.Repeated -> rows
    }
}
