/*
 * Copyright (c) 2008, SQL Power Group Inc.
 *
 * This file is part of Power*Architect.
 *
 * Power*Architect is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * Power*Architect is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>. 
 */

package ca.sqlpower.architect.ddl;

import java.sql.SQLException;

/**
 * DDL generator for SQL Server 2012 and newer, including Azure SQL. It uses the
 * data types that replaced the deprecated ones of the older versions: DATE,
 * TIME, DATETIME2, VARCHAR(MAX), VARBINARY(MAX)...
 */
public class SQLServer2012PlusDDLGenerator extends SQLServer2005DDLGenerator {

    public SQLServer2012PlusDDLGenerator() throws SQLException {
        super();
    }

    @Override
    public void writeHeader() {
        println("-- Created by SQLPower SQLServer 2012+ DDL Generator --");
    }

    @Override
    public String getName() {
        return "Microsoft SQL Server 2012+";
    }

    @Override
    protected String getPlatformName() {
        return "SQL Server 2012+";
    }

    @Override
    protected boolean isSingleDateType() {
        return false;
    }
}
