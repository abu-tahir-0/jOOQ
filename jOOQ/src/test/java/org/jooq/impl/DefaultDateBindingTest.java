/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *  https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jooq.impl;

import static org.jooq.impl.DSL.day;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.using;
import static org.jooq.impl.DSL.val;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.UUID;

import org.jooq.Converters;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.tools.jdbc.MockStatement;
import org.junit.Test;

public class DefaultDateBindingTest {
    private static final LocalDate BEFORE_GREGORIAN_CUTOVER = LocalDate.of(1000, 1, 1);
    private static final LocalDate LEAP_DAY = LocalDate.of(2024, 2, 29);

    @Test
    public void fetchDateBeforeGregorianCutover() throws SQLException {
        try (Connection connection = connection()) {
            Date actual = using(connection, SQLDialect.H2).fetchValue(field("date '1000-01-01'", Date.class));

            assertEquals(BEFORE_GREGORIAN_CUTOVER, actual.toLocalDate());
        }
    }

    @Test
    public void fetchLocalDateBeforeGregorianCutover() throws SQLException {
        try (Connection connection = connection()) {
            LocalDate actual = using(connection, SQLDialect.H2).fetchValue(field("date '1000-01-01'", LocalDate.class));

            assertEquals(BEFORE_GREGORIAN_CUTOVER, actual);
        }
    }

    @Test
    public void bindDateBeforeGregorianCutover() throws SQLException {
        try (Connection connection = connection()) {
            Integer actual = using(connection, SQLDialect.H2).fetchValue(day(val(Date.valueOf(BEFORE_GREGORIAN_CUTOVER))));

            assertEquals(Integer.valueOf(1), actual);
        }
    }

    @Test
    public void inlineDateBeforeGregorianCutover() throws SQLException {
        try (Connection connection = connection()) {
            Integer actual = using(connection, SQLDialect.H2).fetchValue(day(inline(Date.valueOf(BEFORE_GREGORIAN_CUTOVER))));

            assertEquals(Integer.valueOf(1), actual);
        }
    }

    @Test
    public void fetchNullDate() throws SQLException {
        try (Connection connection = connection()) {
            Date actual = using(connection, SQLDialect.H2).fetchValue(field("cast(null as date)", Date.class));

            assertNull(actual);
        }
    }

    @Test
    public void getCallableDateBeforeGregorianCutover() throws SQLException {
        Date actual = callableDate(BEFORE_GREGORIAN_CUTOVER);

        assertEquals(BEFORE_GREGORIAN_CUTOVER, actual.toLocalDate());
    }

    @Test
    public void getNullCallableDate() throws SQLException {
        assertNull(callableDate(null));
    }

    @Test
    public void modernDatesRemainUnchanged() throws SQLException {
        try (Connection connection = connection()) {
            DSLContext ctx = using(connection, SQLDialect.H2);
            Date value = Date.valueOf(LEAP_DAY);

            assertEquals(LEAP_DAY, ctx.fetchValue(field("date '2024-02-29'", Date.class)).toLocalDate());
            assertEquals(LEAP_DAY, ctx.fetchValue(field("date '2024-02-29'", LocalDate.class)));
            assertEquals(Integer.valueOf(29), ctx.fetchValue(day(val(value))));
            assertEquals(value, ctx.fetchValue(val(value)));
        }
    }

    private static Date callableDate(LocalDate value) throws SQLException {
        DSLContext ctx = using(SQLDialect.H2);
        DefaultBinding.DefaultDateBinding<Date> binding = new DefaultBinding.DefaultDateBinding<>(SQLDataType.DATE, Converters.identity(Date.class));
        Date legacyDate = value == null ? null : Date.valueOf(value.minusDays(5));

        try (CallableStatement statement = new MockStatement(null, null) {
            @Override
            public Date getDate(int parameterIndex) {
                return legacyDate;
            }

            @Override
            public <T> T getObject(int parameterIndex, Class<T> type) {
                return type.cast(value);
            }
        }) {
            return binding.get0(new DefaultBindingGetStatementContext<>(new DefaultExecuteContext(ctx.configuration()), statement, 1));
        }
    }

    private static Connection connection() throws SQLException {
        return DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID());
    }
}
