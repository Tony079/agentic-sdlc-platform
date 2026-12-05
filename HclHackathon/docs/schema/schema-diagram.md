# Customer Master Data Schema: ER diagram

Source: `Customer_Master_Data_Schema.numbers`. Column names and types are exactly as written in the file, including the original spellings `Passsword` and `EmailAdress2`. Rendered image: [schema-diagram.png](schema-diagram.png). Source page: [schema-diagram.html](schema-diagram.html).

```mermaid
erDiagram
    Users ||--o| Customer : "Customer.UserId"
    Customer ||--o{ Address : "Address.CustId"
    Customer ||--o{ Document : "Document.CustId"
    Customer ||--o{ CardDetails : "CardDetails.CustId (inferred)"
    Users ||--o{ CardDetails : "CardDetails.ApprovedBy (inferred)"

    Users {
        BigInt Id PK "inferred"
        Varchar(100) UserName
        Varchar(100) Passsword
        Varchar(100) Role
    }
    Customer {
        BigInt Id PK "AutoIncrement"
        Varchar(100) FirstName
        Varchar(100) MiddleName "Optional"
        Varchar(100) LastName
        DateTime DateOfBirth
        varchar(1) Gender
        BigInt Mobile
        Varchar(100) EmailAddress1
        Varchar(100) EmailAdress2
        Varchar(50) EmpStatus
        Varchar(50) EmpType
        Varchar(100) OrgName
        BigDecimal TotalIncome
        BigInt cibilScore
        smallint NoOfCards
        Timestamp CreatedOn
        BigInt UserId FK "-> Users"
    }
    Address {
        BigInt Id PK "inferred"
        Varchar(255) AddressLine1
        Varchar(255) AddressLine2 "Optional"
        varchar(15) AdrsType
        varchar(50) City
        varchar(50) State
        varchar(50) Country
        BigInt Pincode
        BigInt CustId FK "-> Customer.Id"
    }
    Document {
        BigInt Id PK "inferred"
        Varchar(50) DocType
        Varchar(50) DocNumber
        Blob DocImg
        BigInt CustId FK "-> Customer.Id"
        Varchar(50) VerificationStatus
    }
    CardDetails {
        BigInt Id PK
        BigInt CardNumber
        Varchar(10) CardType
        BigInt Pin
        DateTime ExpDate
        BigInt Cvv
        BigInt CustId FK "inferred -> Customer.Id"
        DateTime ApprovedDate
        BigInt ApprovedBy FK "inferred -> Users.Id"
        Boolean firstTimeLogin
    }
```

"Inferred" means the file declares no constraint for that column; the key or link is implied by the column name and type.

## Endpoint → tables involved (from the same file)

| # | Method | Endpoint | Tables involved |
| --- | --- | --- | --- |
| 1 | POST | `/customers` | Customer, Address, Document |
| 2 | GET | `/customers/{customerId}` | Customer, Address, Document |
| 3 | POST | `/customers/{customerId}/credit-score` | Customer |
| 4 | GET | `/customers/{customerId}/credit-score` | Customer |
| 5 | POST | `/cards/allocate/{customerId}` | Customer, CardDetails, Document |
| 6 | GET | `/customers/{customerId}/cards` | CardDetails |
| 7 | POST | `/auth/login` | Users, Customer, CardDetails, Document |
| 8 | PUT | `/cards/change-pin` | CardDetails |
